package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ClientPriceService;
import com.tigtech.misslaura.booking.application.ClientService;
import com.tigtech.misslaura.booking.application.ClientDirectoryService;
import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.booking.domain.ConsentSource;
import com.tigtech.misslaura.booking.domain.SegmentFilter;
import com.tigtech.misslaura.booking.domain.ServiceMatch;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/clients")
@Tag(name = "Owner: clients")
public class OwnerClientController {

    private final ClientService clients;
    private final ClientPriceService clientPrices;
    private final ClientDirectoryService directory;

    public OwnerClientController(ClientService clients, ClientPriceService clientPrices, ClientDirectoryService directory) {
        this.clients = clients;
        this.clientPrices = clientPrices;
        this.directory = directory;
    }

    /** The client-level rules; a null field means "inherit". */
    public record ClientRulesBody(
            Boolean showPrices,
            @Min(0) Integer minNoticeMinutes,
            @Min(1) @Max(730) Integer maxAdvanceDays,
            @Min(0) Integer cancellationNoticeHours,
            ServiceSelection serviceSelection,
            UUID defaultServiceId,
            @Schema(description = "Her own deposit in cents (0 means none); null inherits what each service asks") @Min(0) Integer depositCents,
            Boolean askAgreedPrice,
            @Schema(description = "Her own survey; null inherits unless noSurvey is true") UUID surveyId,
            Boolean noSurvey,
            @Schema(description = "ONLINE, MANUAL or both; null inherits") Set<PaymentMode> paymentModes
    ) {

        static ClientRulesBody of(RuleSet r) {
            return new ClientRulesBody(r.showPrices(), r.minNoticeMinutes(), r.maxAdvanceDays(), r.cancellationNoticeHours(),
                    r.serviceSelection(), r.defaultServiceId(), r.depositCents(), r.askAgreedPrice(), r.surveyId(), r.noSurvey(),
                    r.paymentModes());
        }

        static ClientRulesBody of(EffectiveBookingRules r) {
            return new ClientRulesBody(r.showPrices(), r.minNoticeMinutes(), r.maxAdvanceDays(), r.cancellationNoticeHours(),
                    r.serviceSelection(), r.defaultServiceId(), r.clientDepositCents(), r.askAgreedPrice(), r.surveyId(),
                    r.surveyId() == null ? Boolean.TRUE : null, r.paymentModes());
        }

        RuleSet toRuleSet() {
            return new RuleSet(showPrices, minNoticeMinutes, maxAdvanceDays, cancellationNoticeHours, null, serviceSelection,
                    defaultServiceId, null, askAgreedPrice, surveyId, noSurvey,
                    paymentModes == null || paymentModes.isEmpty() ? null : paymentModes, null, null, null, depositCents);
        }
    }

    public record PriceBody(@NotNull UUID serviceId, @Min(0) int priceCents, @Min(0) Integer depositCents) {
    }

    public record PricesBody(@Valid List<PriceBody> prices) {
    }

    public record ClientResponse(UUID id, String fullName, String phone, String email, String instagram, String notes,
                                 Instant createdAt, UUID groupId, boolean bookingBlocked, ClientRulesBody rules,
                                 boolean marketingConsent, Instant marketingConsentAt, ConsentSource marketingConsentSource,
                                 @Schema(description = "Day and month only, owner only, used for birthday points") Integer birthdayMonth,
                                 Integer birthdayDay) {

        static ClientResponse from(ClientView c) {
            return new ClientResponse(c.id(), c.fullName(), c.phone(), c.email(), c.instagram(), c.notes(), c.createdAt(),
                    c.groupId(), c.bookingBlocked(), ClientRulesBody.of(c.rules()), c.marketingConsent(), c.marketingConsentAt(),
                    c.marketingConsentSource(), c.birthdayMonth(), c.birthdayDay());
        }
    }

    public record ConsentRequest(boolean consent) {
    }

    public record ClientDetailResponse(ClientResponse client, List<OwnerAppointmentResponse> appointments,
                                       @Schema(description = "What she inherits where her own rules are empty") ClientRulesBody inheritedRules) {
    }

    public record GroupRequest(@Schema(description = "Null removes her from any group") UUID groupId) {
    }

    public record BlockedRequest(boolean blocked) {
    }

    public record ClientRequest(
            @NotBlank @Size(max = 160) String fullName,
            @Size(max = 40) String phone,
            @Size(max = 200) String email,
            @Size(max = 80) String instagram,
            String notes
    ) {
    }

    @GetMapping
    @Operation(summary = "Search clients by name, phone, email or Instagram (all clients when q is empty)")
    public List<ClientResponse> search(@RequestParam(required = false) String q) {
        return clients.search(q).stream().map(ClientResponse::from).toList();
    }

    @GetMapping("/directory")
    @Operation(summary = "The Clients page: clients with group, services done, visits and last visit, narrowed by filters",
            description = "Every filter is optional. serviceMatch ANY (default) or ALL applies to services. "
                    + "A visit is a booking that took place (confirmed or completed, already started).")
    public List<ClientRowResponse> directory(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Set<UUID> services,
            @RequestParam(required = false) ServiceMatch serviceMatch,
            @RequestParam(required = false) UUID group,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastVisitBefore,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastVisitAfter,
            @RequestParam(required = false) Integer notSeenForMonths,
            @RequestParam(required = false) Integer minVisits,
            @RequestParam(required = false) Integer maxVisits,
            @RequestParam(required = false) Boolean marketingConsent,
            @RequestParam(required = false) Integer minPoints,
            @RequestParam(required = false) Integer maxPoints) {
        SegmentFilter filter = new SegmentFilter(services, serviceMatch, group, lastVisitBefore, lastVisitAfter, notSeenForMonths,
                minVisits, maxVisits, marketingConsent, minPoints, maxPoints);
        return directory.find(filter, q).stream().map(ClientRowResponse::from).toList();
    }

    @GetMapping("/export.csv")
    @Operation(summary = "Download the filtered list as CSV: name, phone, email, Instagram, group, services, last visit",
            description = "purpose=RECORDS (default) is for her own records: everyone in the list, and the file name says it is not for "
                    + "marketing. purpose=CAMPAIGN contains only clients who agreed to hear from the owner, whatever the filters say.")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Set<UUID> services,
            @RequestParam(required = false) ServiceMatch serviceMatch,
            @RequestParam(required = false) UUID group,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastVisitBefore,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastVisitAfter,
            @RequestParam(required = false) Integer notSeenForMonths,
            @RequestParam(required = false) Integer minVisits,
            @RequestParam(required = false) Integer maxVisits,
            @RequestParam(required = false) Boolean marketingConsent,
            @RequestParam(required = false) Integer minPoints,
            @RequestParam(required = false) Integer maxPoints,
            @RequestParam(defaultValue = "RECORDS") ClientDirectoryService.ExportPurpose purpose) {
        SegmentFilter filter = new SegmentFilter(services, serviceMatch, group, lastVisitBefore, lastVisitAfter, notSeenForMonths,
                minVisits, maxVisits, marketingConsent, minPoints, maxPoints);
        return CsvResponses.of(directory.export(filter, purpose, q, "clients"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "A client with their booking history, newest first")
    public ClientDetailResponse get(@PathVariable UUID id) {
        ClientService.ClientDetail detail = clients.get(id);
        EffectiveBookingRules inherited = clients.inheritedRules(detail.client());
        return new ClientDetailResponse(ClientResponse.from(detail.client()),
                detail.appointments().stream().map(OwnerAppointmentResponse::from).toList(),
                ClientRulesBody.of(inherited));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a client's contact details and notes")
    public ClientResponse update(@PathVariable UUID id, @Valid @RequestBody ClientRequest request) {
        return ClientResponse.from(clients.update(id, new ClientService.ClientUpdate(
                request.fullName(), request.phone(), request.email(), request.instagram(), request.notes())));
    }

    @PutMapping("/{id}/group")
    @Operation(summary = "Put a client in a group (or take her out)")
    public ClientResponse assignGroup(@PathVariable UUID id, @RequestBody GroupRequest request) {
        return ClientResponse.from(clients.assignGroup(id, request.groupId()));
    }

    @PutMapping("/{id}/marketing-consent")
    @Operation(summary = "Record that the client agreed (or no longer agrees) to hear about offers and news",
            description = "For consent given in person; consent ticked on the booking form is recorded automatically.")
    public ClientResponse setMarketingConsent(@PathVariable UUID id, @RequestBody ConsentRequest request) {
        return ClientResponse.from(clients.setMarketingConsent(id, request.consent()));
    }

    @PutMapping("/{id}/booking-blocked")
    @Operation(summary = "Block or unblock online booking for a client",
            description = "While blocked, a booking with her phone or email is refused on every link, and blocking revokes her personal links. "
                    + "Her existing bookings stay as they are and she can still cancel them.")
    public ClientResponse setBlocked(@PathVariable UUID id, @RequestBody BlockedRequest request) {
        return ClientResponse.from(clients.setBookingBlocked(id, request.blocked()));
    }

    @PutMapping("/{id}/rules")
    @Operation(summary = "Replace the rules that apply to this client only", description = "A null field inherits; false and 0 are real values.")
    public ClientResponse updateRules(@PathVariable UUID id, @Valid @RequestBody ClientRulesBody request) {
        return ClientResponse.from(clients.updateRules(id, request.toRuleSet()));
    }

    @GetMapping("/{id}/prices")
    @Operation(summary = "The client's own prices per service",
            description = "Her price (and optional deposit) for a service beats the group's and the catalog's, on her personal links "
                    + "and when the owner books for her. Group links always use the group's prices.")
    public PricesBody prices(@PathVariable UUID id) {
        clients.get(id);
        return toBody(clientPrices.of(id));
    }

    @PutMapping("/{id}/prices")
    @Operation(summary = "Replace the client's own prices", description = "The list is the full set; a service not listed has no client price.")
    public PricesBody replacePrices(@PathVariable UUID id, @Valid @RequestBody PricesBody request) {
        List<ClientPriceService.ClientPrice> given = (request.prices() == null ? List.<PriceBody>of() : request.prices()).stream()
                .map(p -> new ClientPriceService.ClientPrice(p.serviceId(), p.priceCents(), p.depositCents())).toList();
        return toBody(clientPrices.replace(id, given));
    }

    private static PricesBody toBody(List<ClientPriceService.ClientPrice> prices) {
        return new PricesBody(prices.stream().map(p -> new PriceBody(p.serviceId(), p.priceCents(), p.depositCents())).toList());
    }
}
