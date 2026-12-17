package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.domain.SurveyView;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.catalog.application.BookingLinkService;
import com.tigtech.misslaura.catalog.application.RulesResolver;
import com.tigtech.misslaura.catalog.domain.BookingLinkContext;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.PaymentMode;
import com.tigtech.misslaura.catalog.domain.SchedulingMode;
import com.tigtech.misslaura.scheduling.application.AvailabilityService;
import com.tigtech.misslaura.scheduling.application.SlotQuery;
import com.tigtech.misslaura.scheduling.domain.Slot;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

/**
 * Everything a visitor of one booking link may see or do: which services it offers under its rules, what is free,
 * and what a booking would be. The booking flow uses the same code, so what the page shows is what the server accepts.
 */
@Service
public class PublicLinkService {

    static final String SERVICE_UNAVAILABLE = "This service is not available.";

    private final BookingLinkService links;
    private final RulesResolver rules;
    private final ClientService clients;
    private final AvailabilityService availability;
    private final PaymentService payments;
    private final SurveyService surveys;
    private final ClientPriceService clientPrices;

    public PublicLinkService(BookingLinkService links, RulesResolver rules, ClientService clients, AvailabilityService availability,
                             PaymentService payments, SurveyService surveys, ClientPriceService clientPrices) {
        this.payments = payments;
        this.surveys = surveys;
        this.clientPrices = clientPrices;
        this.links = links;
        this.rules = rules;
        this.clients = clients;
        this.availability = availability;
    }

    /** A usable link, the rules in force for whoever opens it, and (for a personal link) her client record. */
    public record Resolved(BookingLinkContext context, EffectiveBookingRules rules, Optional<ClientEntity> client) {
    }

    /** What is being booked: the offered service (null for a time-only booking), how it is scheduled and how long it takes. */
    public record Selection(OfferedService service, SchedulingMode mode, int durationMinutes) {
    }

    /** The page of a link: its services (with a known client's own prices), and the survey that applies, if any. */
    public record Page(Resolved resolved, List<OfferedService> services, SurveyView survey) {
    }

    /**
     * Resolves the link, or 404 with the one message every inactive link gives. A personal link also stops working
     * when its client is gone or may no longer book online. Client-level rules apply only through a personal link:
     * an anonymous visitor gets the link's rules.
     */
    @Transactional(readOnly = true)
    public Resolved resolve(String slug) {
        BookingLinkContext context = links.resolveUsable(slug);
        Optional<ClientEntity> client = Optional.empty();
        if (context.link().isPersonal()) {
            client = clients.byId(context.link().clientId());
            if (client.isEmpty() || client.get().isBookingBlocked()) {
                throw ApplicationException.notFound(BookingLinkService.LINK_GONE);
            }
        }
        EffectiveBookingRules effective = rules.forLink(context.group(), context.link(), client.map(ClientEntity::ruleSet).orElse(null));
        return new Resolved(context, effective, client);
    }

    @Transactional(readOnly = true)
    public Page page(String slug) {
        Resolved resolved = resolve(slug);
        List<OfferedService> services = switch (resolved.rules().serviceSelection()) {
            case CLIENT_CHOOSES -> resolved.context().services();
            case PRESET -> presetOf(resolved).map(List::of).orElse(List.of());
            case TIME_ONLY -> List.of();
        };
        List<OfferedService> priced = services.stream().map(o -> clientPrices.apply(o, resolved.client(), ClientIdentity.PERSONAL_LINK)).toList();
        SurveyView survey = resolved.rules().surveyId() == null ? null : surveys.forClient(resolved.rules().surveyId());
        return new Page(resolved, priced, survey);
    }

    /**
     * The ways to pay that the page offers. Card payment is left out when it is not connected and another way exists,
     * so the client is never offered something that cannot work.
     */
    public Set<PaymentMode> paymentModes(EffectiveBookingRules effective) {
        Set<PaymentMode> modes = EnumSet.noneOf(PaymentMode.class);
        modes.addAll(effective.paymentModes());
        if (modes.size() > 1 && !payments.onlineEnabled()) {
            modes.remove(PaymentMode.ONLINE);
        }
        return modes;
    }

    /** Applies the link's service-selection mode. {@code serviceId} matters only when the client chooses. */
    public Selection select(Resolved resolved, UUID serviceId) {
        EffectiveBookingRules effective = resolved.rules();
        switch (effective.serviceSelection()) {
            case CLIENT_CHOOSES -> {
                if (serviceId == null) {
                    throw ApplicationException.badRequest("Please choose a service.");
                }
                OfferedService offered = resolved.context().offered(serviceId);
                if (offered == null) {
                    throw ApplicationException.notFound(SERVICE_UNAVAILABLE);
                }
                return of(offered);
            }
            case PRESET -> {
                OfferedService offered = presetOf(resolved).orElseThrow(() -> ApplicationException.notFound(SERVICE_UNAVAILABLE));
                return of(offered);
            }
            default -> {
                return new Selection(null, SchedulingMode.FIXED_SLOTS, effective.timeOnlyDurationMinutes());
            }
        }
    }

    public SlotQuery query(Resolved resolved, Selection selection) {
        UUID personalLinkId = resolved.context().link().isPersonal() ? resolved.context().link().id() : null;
        return new SlotQuery(resolved.context().group().calendarId(), resolved.context().group().id(), personalLinkId,
                selection.mode(), selection.durationMinutes(), resolved.rules(), false, null);
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<Slot>> freeSlots(Resolved resolved, Selection selection, LocalDate from, LocalDate to) {
        return availability.freeSlots(query(resolved, selection), from, to);
    }

    private Optional<OfferedService> presetOf(Resolved resolved) {
        UUID preset = resolved.rules().defaultServiceId();
        return preset == null ? Optional.empty() : Optional.ofNullable(resolved.context().offered(preset));
    }

    private static Selection of(OfferedService offered) {
        return new Selection(offered, offered.service().schedulingMode(), offered.service().durationMinutes());
    }
}
