package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.StaffChoice;
import com.tigtech.misslaura.catalog.domain.StaffRule;
import com.tigtech.misslaura.scheduling.application.StaffService;
import com.tigtech.misslaura.scheduling.domain.StaffView;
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
    private final ClientGroupService groups;
    private final StaffService staff;

    public PublicLinkService(BookingLinkService links, RulesResolver rules, ClientService clients, AvailabilityService availability,
                             PaymentService payments, SurveyService surveys, ClientPriceService clientPrices, ClientGroupService groups,
                             StaffService staff) {
        this.groups = groups;
        this.staff = staff;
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

    /**
     * The page of a link: its services (with a known client's own prices), the survey that applies, if any, how the
     * staff member is picked, and the staff members the client may choose from (empty unless she chooses).
     */
    public record Page(Resolved resolved, List<OfferedService> services, SurveyView survey, StaffChoice staffChoice, List<StaffView> staffOptions) {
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
        StaffChoice choice = staff.inUse() ? staffRule(resolved).choice() : StaffChoice.AUTOMATIC;
        List<StaffView> options = choice == StaffChoice.CLIENT_CHOOSES ? staff.active() : List.of();
        return new Page(resolved, priced, survey, choice, options);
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

    public SlotQuery query(Resolved resolved, Selection selection, UUID chosenStaffId) {
        UUID personalLinkId = resolved.context().link().isPersonal() ? resolved.context().link().id() : null;
        UUID serviceId = selection.service() == null ? null : selection.service().service().id();
        return new SlotQuery(resolved.context().group().calendarId(), resolved.context().group().id(), personalLinkId,
                selection.mode(), selection.durationMinutes(), resolved.rules(), false, null, serviceId, staffFor(resolved, serviceId, chosenStaffId));
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<Slot>> freeSlots(Resolved resolved, Selection selection, UUID chosenStaffId, LocalDate from, LocalDate to) {
        return availability.freeSlots(query(resolved, selection, chosenStaffId), from, to);
    }

    /** The link's staff setting, else its group's, else automatic. */
    public StaffRule staffRule(Resolved resolved) {
        return StaffRule.resolve(groups.staffRule(resolved.context().group().id()), links.staffRule(resolved.context().link().id()));
    }

    /**
     * The one staff member the booking must go to, or null for anyone free: the flow's own when it is fixed, the
     * client's choice when she may choose, else nobody in particular.
     */
    private UUID staffFor(Resolved resolved, UUID serviceId, UUID chosen) {
        if (!staff.inUse()) {
            return null;
        }
        StaffRule rule = staffRule(resolved);
        return switch (rule.choice()) {
            case FIXED -> rule.staffId();
            case CLIENT_CHOOSES -> {
                if (chosen == null) {
                    yield null;
                }
                StaffView picked = staff.find(chosen).filter(StaffView::active)
                        .orElseThrow(() -> ApplicationException.notFound("That person is not available. Please choose someone else."));
                if (!picked.does(serviceId)) {
                    throw ApplicationException.badRequest(picked.name() + " does not do this service. Please choose someone else.");
                }
                yield picked.id();
            }
            case AUTOMATIC -> null;
        };
    }

    private Optional<OfferedService> presetOf(Resolved resolved) {
        UUID preset = resolved.rules().defaultServiceId();
        return preset == null ? Optional.empty() : Optional.ofNullable(resolved.context().offered(preset));
    }

    private static Selection of(OfferedService offered) {
        return new Selection(offered, offered.service().schedulingMode(), offered.service().durationMinutes());
    }
}
