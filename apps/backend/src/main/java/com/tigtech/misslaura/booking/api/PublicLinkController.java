package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.catalog.domain.StaffChoice;
import com.tigtech.misslaura.booking.application.LoyaltyService;
import com.tigtech.misslaura.booking.application.PublicLinkService;
import com.tigtech.misslaura.booking.domain.SurveyDateMode;
import com.tigtech.misslaura.booking.domain.SurveyQuestionType;
import com.tigtech.misslaura.booking.domain.SurveyPosition;
import com.tigtech.misslaura.booking.domain.SurveyView;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.domain.DisplayStyle;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The public face of a booking link. Everything is scoped to the link: nothing of another group is ever sent. */
@RestController
@RequestMapping("/api/public")
@Tag(name = "Public booking")
@SecurityRequirements
public class PublicLinkController {

    static final int MAX_DAYS = 62;

    private final BookingLinkService links;
    private final PublicLinkService publicLinks;
    private final BusinessSettingsService settings;
    private final LoyaltyService loyalty;

    public PublicLinkController(BookingLinkService links, PublicLinkService publicLinks, BusinessSettingsService settings,
                                LoyaltyService loyalty) {
        this.loyalty = loyalty;
        this.links = links;
        this.publicLinks = publicLinks;
        this.settings = settings;
    }

    public record LinkSummary(String slug, String name, String description) {
    }

    public record PublicService(
            UUID id, String name, String description, int durationMinutes,
            @Schema(description = "Null when prices are hidden for this link") Integer priceCents,
            @Schema(description = "Null when prices are hidden for this link") Integer depositCents,
            String currency,
            @Schema(description = "Its photos, the card's picture first; empty for none") List<String> photoUrls
    ) {
    }

    public record Prefill(String fullName, String phone, String email) {
    }

    public record PublicQuestion(
            UUID id, String label, String helpText, SurveyQuestionType type, List<String> options, boolean required,
            @Schema(description = "Show this question only when the earlier question showIfQuestionId has the answer showIfAnswer")
            UUID showIfQuestionId, String showIfAnswer,
            @Schema(description = "Number questions: the allowed range, each end optional") BigDecimal numberMin, BigDecimal numberMax,
            @Schema(description = "Date questions: DATE, TIME or DATE_TIME") SurveyDateMode dateMode
    ) {
    }

    public record PublicSurvey(UUID id, String intro, SurveyPosition position, List<PublicQuestion> questions) {

        static PublicSurvey of(SurveyView s) {
            return new PublicSurvey(s.id(), s.intro(), s.position(), s.activeQuestions().stream()
                    .map(q -> new PublicQuestion(q.id(), q.label(), q.helpText(), q.type(), q.options(), q.required(),
                            q.showIfQuestionId(), q.showIfAnswer(), q.numberMin(), q.numberMax(),
                            q.type() == SurveyQuestionType.DATE ? q.effectiveDateMode() : null)).toList());
        }
    }

    public record LinkPageResponse(
            String slug,
            String name,
            String description,
            String businessName,
            String bookingIntro,
            String timeZone,
            ServiceSelection serviceSelection,
            @Schema(description = "LIST: a plain list of services. CATALOG: cards with photos and a detail page per service")
            DisplayStyle displayStyle,
            boolean showPrices,
            @Schema(description = "How far ahead this link can be booked, under its rules") int maxAdvanceDays,
            int cancellationNoticeHours,
            @Schema(description = "CLIENT_CHOOSES: the services to pick from. PRESET: the one service that will be booked. TIME_ONLY: empty.")
            List<PublicService> services,
            @Schema(description = "Length of a time-only booking; null otherwise") Integer timeOnlyDurationMinutes,
            @Schema(description = "Only for a personal link: her known details, to prefill the form") Prefill prefill,
            boolean personal,
            @Schema(description = "true: the form must ask for the agreed price (agreedPriceCents)") boolean askAgreedPrice,
            @Schema(description = "The survey to show, at its position in the flow; null when none applies") PublicSurvey survey,
            @Schema(description = "The ways to pay on offer; with more than one the client chooses (paymentMode)") List<PaymentMode> paymentModes,
            @Schema(description = "How to pay by cash or transfer; only when MANUAL is on offer") String manualPaymentInstructions,
            @Schema(description = "Her points and next reward. Only on a personal link, and only while the loyalty program is on; "
                    + "never on a group link") PublicLoyalty loyalty,
            @Schema(description = "CLIENT_CHOOSES: show the staff step (staff, plus \"anyone\"). AUTOMATIC and FIXED: no staff step.")
            StaffChoice staffChoice,
            @Schema(description = "The staff members she may choose from; only with CLIENT_CHOOSES") List<PublicStaff> staff
    ) {
    }

    @Schema(description = "A staff member the client may choose. serviceIds empty: they do every service.")
    public record PublicStaff(UUID id, String name, String color, java.util.Set<UUID> serviceIds) {
    }

    public record PublicNextReward(String name, int pointsCost, long pointsToGo) {
    }

    public record PublicLoyalty(long points, PublicNextReward nextReward) {
    }

    public record PublicAvailabilityResponse(
            String linkSlug,
            String timeZone,
            int durationMinutes,
            @Schema(description = "Free start times per day") Map<LocalDate, List<Instant>> days,
            @Schema(description = "The same free times with their end: a fixed slot ends where its range ends") Map<LocalDate, List<FreeTime>> slots) {
    }

    public record FreeTime(Instant startAt, Instant endAt) {
    }

    @GetMapping("/links")
    @Operation(summary = "The booking links listed on the public index",
            description = "Only listed, usable, non-personal links. Unlisted links are reachable only by their address.")
    public List<LinkSummary> list() {
        return links.listPublic().stream().map(PublicLinkController::summary).toList();
    }

    @GetMapping("/links/{slug}")
    @Operation(summary = "What a visitor of this link sees: its services and prices, per its rules")
    @ApiResponse(responseCode = "404", description = "Unknown, inactive, revoked, expired or used-up link: always the same message")
    public LinkPageResponse page(@PathVariable String slug) {
        PublicLinkService.Page page = publicLinks.page(slug);
        var resolved = page.resolved();
        var rules = resolved.rules();
        var settingsView = settings.get();
        BookingLinkView link = resolved.context().link();
        var modes = publicLinks.paymentModes(rules);
        List<PublicService> services = page.services().stream().map(o -> service(o, rules.showPrices())).toList();
        Prefill prefill = resolved.client().map(c -> new Prefill(c.getFullName(), c.getPhone(), c.getEmail())).orElse(null);
        return new LinkPageResponse(link.slug(), link.name(), link.description(), settingsView.businessName(), settingsView.bookingIntro(),
                settingsView.timeZone(), rules.serviceSelection(), resolved.context().group().displayStyle(), rules.showPrices(), rules.maxAdvanceDays(), rules.cancellationNoticeHours(), services,
                rules.serviceSelection() == ServiceSelection.TIME_ONLY ? rules.timeOnlyDurationMinutes() : null, prefill, link.isPersonal(),
                rules.askAgreedPrice(), page.survey() == null ? null : PublicSurvey.of(page.survey()), modes.stream().toList(),
                modes.contains(PaymentMode.MANUAL) ? rules.manualPaymentInstructions() : null, loyaltyOf(link, resolved), page.staffChoice(),
                page.staffOptions().stream().map(s -> new PublicStaff(s.id(), s.name(), s.color(), s.allServices() ? java.util.Set.of() : s.serviceIds())).toList());
    }

    /** Points are shown only to whoever holds her personal link: a phone or email typed on a group link proves nothing. */
    private PublicLoyalty loyaltyOf(BookingLinkView link, PublicLinkService.Resolved resolved) {
        if (!link.isPersonal() || resolved.client().isEmpty()) {
            return null;
        }
        return loyalty.standingForClient(resolved.client().get().getId())
                .map(s -> new PublicLoyalty(s.balance(), s.next() == null ? null
                        : new PublicNextReward(s.next().name(), s.next().pointsCost(), s.next().pointsToGo())))
                .orElse(null);
    }

    @GetMapping("/availability")
    @Operation(summary = "Free start times for a link, per day",
            description = "Only the times this link offers, under its rules: fixed slots or open windows, minimum notice, maximum advance and "
                    + "the occupancy of its calendar. service is needed only when the client chooses. At most 62 days per call.")
    @ApiResponse(responseCode = "404", description = "Inactive link (always the same message) or a service the link does not offer")
    public PublicAvailabilityResponse availability(
            @RequestParam String link,
            @RequestParam(required = false) UUID service,
            @RequestParam(required = false) UUID staff,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from)) {
            throw ApplicationException.badRequest("\"to\" must not be before \"from\".");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw ApplicationException.badRequest("Ask for at most " + MAX_DAYS + " days at a time.");
        }
        PublicLinkService.Resolved resolved = publicLinks.resolve(link);
        PublicLinkService.Selection selection = publicLinks.select(resolved, service);
        Map<LocalDate, List<Slot>> slots = publicLinks.freeSlots(resolved, selection, staff, from, to);
        Map<LocalDate, List<Instant>> days = new LinkedHashMap<>();
        Map<LocalDate, List<FreeTime>> withEnds = new LinkedHashMap<>();
        slots.forEach((date, list) -> {
            days.put(date, list.stream().map(Slot::start).toList());
            withEnds.put(date, list.stream().map(slot -> new FreeTime(slot.start(), slot.end())).toList());
        });
        return new PublicAvailabilityResponse(link, settings.get().timeZone(), selection.durationMinutes(), days, withEnds);
    }

    private static LinkSummary summary(BookingLinkView link) {
        return new LinkSummary(link.slug(), link.name(), link.description());
    }

    private static PublicService service(OfferedService offered, boolean showPrices) {
        ServiceView s = offered.service();
        return new PublicService(s.id(), s.name(), s.description(), s.durationMinutes(),
                showPrices ? offered.priceCents() : null, showPrices ? offered.depositCents() : null, s.currency(), s.photoUrls());
    }
}
