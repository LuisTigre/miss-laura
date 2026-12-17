package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.LoyaltyService;
import com.tigtech.misslaura.booking.domain.EarnMode;
import com.tigtech.misslaura.booking.domain.LoyaltyEntry;
import com.tigtech.misslaura.booking.domain.LoyaltyGroupTerms;
import com.tigtech.misslaura.booking.domain.LoyaltyReason;
import com.tigtech.misslaura.booking.domain.LoyaltyRewardView;
import com.tigtech.misslaura.booking.domain.LoyaltySettings;
import com.tigtech.misslaura.booking.domain.RewardType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The points program for the owner: rules and rewards, a client's points, and rewards used on an appointment. */
@RestController
@RequestMapping("/api/owner")
@Tag(name = "Owner: loyalty")
public class OwnerLoyaltyController {

    private final LoyaltyService loyalty;

    public OwnerLoyaltyController(LoyaltyService loyalty) {
        this.loyalty = loyalty;
    }

    // ---- bodies

    public record SettingsBody(
            boolean enabled,
            @NotNull EarnMode earnMode,
            @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal earnRate,
            @Schema(description = "Points older than this many months expire; null: never") @Min(1) @Max(120) Integer expireAfterMonths,
            @Min(0) int welcomePoints,
            @Schema(description = "Points on a client's birthday; null or 0: none") @Min(0) Integer birthdayPoints
    ) {

        static SettingsBody of(LoyaltySettings s) {
            return new SettingsBody(s.enabled(), s.earnMode(), s.earnRate(), s.expireAfterMonths(), s.welcomePoints(), s.birthdayPoints());
        }

        LoyaltySettings toSettings() {
            return new LoyaltySettings(enabled, earnMode, earnRate, expireAfterMonths, welcomePoints, birthdayPoints);
        }
    }

    public record GroupTermsBody(
            UUID groupId, String groupName,
            @Schema(description = "true: clients of this group do not earn points") boolean optedOut,
            @Schema(description = "Earn faster or slower: 1.5 earns half as much again") @DecimalMin("0") @DecimalMax("10") BigDecimal multiplier,
            @Schema(description = "Null inherits the business mode") EarnMode earnMode,
            @Schema(description = "Null inherits the business rate") @DecimalMin("0") BigDecimal earnRate
    ) {

        LoyaltyGroupTerms toTerms(UUID id) {
            return new LoyaltyGroupTerms(id, optedOut, multiplier, earnMode, earnRate);
        }
    }

    public record RewardBody(
            UUID id,
            @NotNull @Size(min = 1, max = 120) String name,
            @NotNull @Min(1) Integer pointsCost,
            @NotNull RewardType type,
            @Schema(description = "Only for FREE_SERVICE") UUID serviceId,
            @Schema(description = "Cents for DISCOUNT_AMOUNT, percent (1 to 100) for DISCOUNT_PERCENT") Integer value,
            Boolean active,
            Integer sortOrder
    ) {

        static RewardBody of(LoyaltyRewardView r) {
            return new RewardBody(r.id(), r.name(), r.pointsCost(), r.type(), r.serviceId(), r.value(), r.active(), r.sortOrder());
        }

        LoyaltyService.RewardCommand toCommand() {
            return new LoyaltyService.RewardCommand(name, pointsCost, type, serviceId, value, active, sortOrder);
        }
    }

    public record LoyaltyConfigResponse(SettingsBody settings, List<GroupTermsBody> groups, List<RewardBody> rewards) {
    }

    public record GoalBody(UUID rewardId, String name, int pointsCost, long pointsToGo) {

        static GoalBody of(LoyaltyService.RewardGoal g) {
            return g == null ? null : new GoalBody(g.rewardId(), g.name(), g.pointsCost(), g.pointsToGo());
        }
    }

    public record EntryBody(long id, int points, LoyaltyReason reason, UUID appointmentId, UUID rewardId, String note, Instant createdAt,
                            String createdBy, Long reversesId) {

        static EntryBody of(LoyaltyEntry e) {
            return new EntryBody(e.id(), e.points(), e.reason(), e.appointmentId(), e.rewardId(), e.note(), e.createdAt(), e.createdBy(),
                    e.reversesId());
        }
    }

    public record ClientLoyaltyResponse(boolean enabled, long balance, GoalBody nextReward, List<EntryBody> history,
                                        List<RewardBody> affordable) {
    }

    public record AdjustRequest(@Schema(description = "Positive adds points, negative takes them away") int points,
                                @NotNull @Size(min = 1, max = 300) String note) {
    }

    public record StandingResponse(long balance, GoalBody nextReward) {
    }

    public record BirthdayRequest(@Schema(description = "1 to 12; null with a null day clears the birthday") Integer month, Integer day) {
    }

    public record AppointmentLoyaltyResponse(boolean enabled, boolean canRedeem, String reason, long balance,
                                             OwnerAppointmentResponse.LoyaltyBody used, List<RewardBody> affordable, GoalBody nextReward) {
    }

    public record RedeemRequest(@NotNull UUID rewardId) {
    }

    public record BalanceBody(UUID clientId, String clientName, long balance) {
    }

    public record ActivityBody(long id, UUID clientId, String clientName, int points, LoyaltyReason reason, String note, String rewardName,
                               Instant createdAt, String createdBy) {
    }

    public record OverviewResponse(boolean enabled, int clientsWithPoints, long pointsOutstanding, List<BalanceBody> top,
                                   List<ActivityBody> recent) {
    }

    // ---- settings and rewards

    @GetMapping("/loyalty")
    @Operation(summary = "The loyalty rules, the terms of each client group and the rewards",
            description = "The program is off by default. While it is off nothing is written to the ledger and nothing about points reaches a client.")
    public LoyaltyConfigResponse config() {
        return new LoyaltyConfigResponse(SettingsBody.of(loyalty.settings()),
                loyalty.groupTerms().stream().map(l -> new GroupTermsBody(l.groupId(), l.groupName(), l.terms().optedOut(),
                        l.terms().multiplier(), l.terms().earnMode(), l.terms().earnRate())).toList(),
                loyalty.rewards().stream().map(RewardBody::of).toList());
    }

    @PutMapping("/loyalty/settings")
    @Operation(summary = "Update the business-wide loyalty rules (including switching the program on or off)")
    public SettingsBody updateSettings(@Valid @RequestBody SettingsBody body) {
        return SettingsBody.of(loyalty.updateSettings(body.toSettings()));
    }

    @PutMapping("/loyalty/groups/{groupId}")
    @Operation(summary = "Set how one client group earns points: opt out, a multiplier, or its own mode and rate")
    public GroupTermsBody updateGroup(@PathVariable UUID groupId, @Valid @RequestBody GroupTermsBody body) {
        LoyaltyGroupTerms saved = loyalty.updateGroupTerms(groupId, body.toTerms(groupId));
        return new GroupTermsBody(groupId, body.groupName(), saved.optedOut(), saved.multiplier(), saved.earnMode(), saved.earnRate());
    }

    @PostMapping("/loyalty/rewards")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a reward")
    public RewardBody createReward(@Valid @RequestBody RewardBody body) {
        return RewardBody.of(loyalty.createReward(body.toCommand()));
    }

    @PutMapping("/loyalty/rewards/{id}")
    @Operation(summary = "Edit a reward or switch it off (rewards are never deleted: the ledger refers to them)")
    public RewardBody updateReward(@PathVariable UUID id, @Valid @RequestBody RewardBody body) {
        return RewardBody.of(loyalty.updateReward(id, body.toCommand()));
    }

    @GetMapping("/loyalty/overview")
    @Operation(summary = "The Loyalty tab: balances and recent points activity")
    public OverviewResponse overview() {
        var o = loyalty.overview();
        return new OverviewResponse(o.enabled(), o.clientsWithPoints(), o.pointsOutstanding(),
                o.top().stream().map(b -> new BalanceBody(b.clientId(), b.clientName(), b.balance())).toList(),
                o.recent().stream().map(a -> new ActivityBody(a.id(), a.clientId(), a.clientName(), a.points(), a.reason(), a.note(),
                        a.rewardName(), a.createdAt(), a.createdBy())).toList());
    }

    // ---- one client

    @GetMapping("/clients/{id}/loyalty")
    @Operation(summary = "A client's points: balance, next reward and history (newest first)")
    public ClientLoyaltyResponse ofClient(@PathVariable UUID id) {
        var c = loyalty.ofClient(id);
        return new ClientLoyaltyResponse(c.enabled(), c.standing().balance(), GoalBody.of(c.standing().next()),
                c.history().stream().map(EntryBody::of).toList(), c.affordable().stream().map(RewardBody::of).toList());
    }

    @PostMapping("/clients/{id}/loyalty/adjust")
    @Operation(summary = "Add or take away points by hand",
            description = "Needs a reason. 409 while the program is off, or when it would take the balance below zero.")
    public StandingResponse adjust(@PathVariable UUID id, @Valid @RequestBody AdjustRequest request, @AuthenticationPrincipal Jwt jwt) {
        var standing = loyalty.adjust(id, request.points(), request.note(), who(jwt));
        return new StandingResponse(standing.balance(), GoalBody.of(standing.next()));
    }

    @PutMapping("/clients/{id}/birthday")
    @Operation(summary = "Set or clear a client's birthday (day and month only)",
            description = "Optional. Used for nothing but birthday points: it is never shown to a client or exported.")
    public OwnerClientController.ClientResponse birthday(@PathVariable UUID id, @RequestBody BirthdayRequest request) {
        return OwnerClientController.ClientResponse.from(loyalty.setBirthday(id, request.month(), request.day()));
    }

    // ---- one appointment

    @GetMapping("/appointments/{id}/loyalty")
    @Operation(summary = "Rewards the client can use on this appointment")
    public AppointmentLoyaltyResponse ofAppointment(@PathVariable UUID id) {
        var a = loyalty.ofAppointment(id);
        return new AppointmentLoyaltyResponse(a.enabled(), a.canRedeem(), a.reason(), a.balance(),
                a.used() == null ? null : new OwnerAppointmentResponse.LoyaltyBody(a.used().rewardId(), a.used().rewardName(),
                        a.used().pointsSpent(), a.used().discountCents()),
                a.affordable().stream().map(RewardBody::of).toList(), GoalBody.of(a.next()));
    }

    @PostMapping("/appointments/{id}/loyalty/redeem")
    @Operation(summary = "Use a reward on an appointment",
            description = "Takes the points, applies the discount (or adds the free service) and writes a REDEEMED line. 409 when the client "
                    + "cannot afford it, even if two requests arrive at once; one reward per appointment.")
    public OwnerAppointmentController.ServicesChangeResponse redeem(@PathVariable UUID id, @Valid @RequestBody RedeemRequest request,
                                                                    @AuthenticationPrincipal Jwt jwt) {
        return OwnerAppointmentController.ServicesChangeResponse.from(loyalty.redeem(id, request.rewardId(), who(jwt)));
    }

    @DeleteMapping("/appointments/{id}/loyalty/redeem")
    @Operation(summary = "Undo the reward used on an appointment", description = "Gives the points back by a reversing line and removes the discount.")
    public OwnerAppointmentController.ServicesChangeResponse undo(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return OwnerAppointmentController.ServicesChangeResponse.from(loyalty.undoRedemption(id, who(jwt)));
    }

    private static String who(Jwt jwt) {
        String email = jwt == null ? null : jwt.getClaimAsString("email");
        return email == null || email.isBlank() ? "owner" : email;
    }
}
