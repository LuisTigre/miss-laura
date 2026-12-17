package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.application.LinkCommand;
import com.tigtech.misslaura.catalog.application.PersonalLinkCommand;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.LinkStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/booking-links")
@Tag(name = "Owner: booking links")
public class OwnerBookingLinkController {

    private final BookingLinkService links;
    private final ClientGroupService groups;
    private final RulesResolver rules;
    private final Clock clock;

    public OwnerBookingLinkController(BookingLinkService links, ClientGroupService groups, RulesResolver rules, Clock clock) {
        this.links = links;
        this.groups = groups;
        this.rules = rules;
        this.clock = clock;
    }

    public record LinkRequest(
            @NotNull UUID groupId,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 80) String slug,
            String description,
            boolean listed,
            boolean active,
            @Valid RuleBody rules,
            Set<UUID> serviceIds,
            String note
    ) {
        LinkCommand toCommand() {
            return new LinkCommand(groupId, name, slug, description, listed, active, rules == null ? null : rules.toRuleSet(), serviceIds, note);
        }
    }

    public record AccessRequest(Instant expiresAt, Integer maxBookings) {
    }

    public record PersonalLinkRequest(
            @NotNull UUID groupId,
            @NotNull UUID clientId,
            @Size(max = 120) String name,
            Instant expiresAt,
            @Schema(description = "Alternative to expiresAt: the link stops working this many hours from now (24, 72, 168 ...)")
            Integer expiresInHours,
            Integer maxBookings,
            Set<UUID> serviceIds,
            String note,
            @Schema(description = "Extra start times for single dates, for example {\"2027-01-09\": [\"14:00\"]}")
            Map<LocalDate, List<LocalTime>> startTimes
    ) {
    }

    public record LinkResponse(
            UUID id,
            UUID groupId,
            String name,
            String slug,
            @Schema(description = "The part of the slug before the random tail; this is the part the owner may edit")
            String readableSlug,
            String description,
            boolean listed,
            boolean active,
            int sortOrder,
            RuleBody rules,
            RuleBody inherited,
            Set<UUID> serviceIds,
            Instant expiresAt,
            Integer maxBookings,
            int bookingsCount,
            Instant revokedAt,
            LinkStatus status,
            UUID clientId,
            UUID replacedByLinkId,
            String note,
            Map<LocalDate, List<LocalTime>> startTimes,
            Instant createdAt
    ) {
    }

    private LinkResponse respond(BookingLinkView l) {
        var group = groups.get(l.groupId());
        String readable = l.slugSuffix() != null && l.slug().endsWith("-" + l.slugSuffix())
                ? l.slug().substring(0, l.slug().length() - l.slugSuffix().length() - 1) : l.slug();
        return new LinkResponse(l.id(), l.groupId(), l.name(), l.slug(), readable, l.description(), l.listed(), l.active(),
                l.sortOrder(), RuleBody.of(l.rules()), RuleBody.of(rules.inheritedByLink(group)), l.serviceIds(), l.expiresAt(),
                l.maxBookings(), l.bookingsCount(), l.revokedAt(), l.access().status(clock.instant()), l.clientId(),
                l.replacedByLinkId(), l.note(), new LinkedHashMap<>(links.startTimesOf(l.id())), l.createdAt());
    }

    @GetMapping
    @Operation(summary = "Booking links, optionally of one group or one client",
            description = "Links that are revoked, expired, used up or inactive are left out unless includeInactive is true. "
                    + "With clientId, that client's personal links (every state).")
    public List<LinkResponse> list(@RequestParam(required = false) UUID groupId,
                                   @RequestParam(required = false) UUID clientId,
                                   @RequestParam(defaultValue = "false") boolean includeInactive) {
        if (clientId != null) {
            return links.listForClient(clientId).stream().map(this::respond).toList();
        }
        return links.list(groupId, includeInactive).stream().map(this::respond).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "One link")
    public LinkResponse get(@PathVariable UUID id) {
        return respond(links.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a link", description = "The server adds a random tail to the slug so the link cannot be guessed.")
    public LinkResponse create(@Valid @RequestBody LinkRequest request) {
        return respond(links.create(request.toCommand()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a link, its readable address, services and rule exceptions")
    public LinkResponse update(@PathVariable UUID id, @Valid @RequestBody LinkRequest request) {
        return respond(links.update(id, request.toCommand()));
    }

    @PostMapping("/{id}/revoke")
    @Operation(summary = "Revoke a link", description = "It stops working immediately. Appointments already booked through it keep their cancel links.")
    public LinkResponse revoke(@PathVariable UUID id) {
        return respond(links.revoke(id));
    }

    @PostMapping("/{id}/regenerate")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Regenerate a link", description = "Creates a new link with the same group, services and rule overrides and revokes the old one.")
    public LinkResponse regenerate(@PathVariable UUID id) {
        return respond(links.regenerate(id));
    }

    @PutMapping("/{id}/access")
    @Operation(summary = "Set or clear the expiry and the booking limit of a link")
    public LinkResponse access(@PathVariable UUID id, @RequestBody AccessRequest request) {
        return respond(links.updateAccess(id, request.expiresAt(), request.maxBookings()));
    }

    @PostMapping("/personal")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a link to one client",
            description = "A personal link prefills the booking form and attaches the booking to that client. "
                    + "It allows one booking unless maxBookings says otherwise.")
    public LinkResponse personal(@Valid @RequestBody PersonalLinkRequest request) {
        Instant expiresAt = request.expiresAt();
        if (expiresAt == null && request.expiresInHours() != null && request.expiresInHours() > 0) {
            expiresAt = clock.instant().plus(Duration.ofHours(request.expiresInHours()));
        }
        return respond(links.createPersonal(new PersonalLinkCommand(request.groupId(), request.clientId(), request.name(),
                expiresAt, request.maxBookings(), request.serviceIds(), request.note(), request.startTimes())));
    }
}
