package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.domain.SurveyAnswerValidator;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.shared.events.BookingContent;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.shared.events.AppointmentCancelled;
import com.tigtech.misslaura.shared.events.AppointmentCompleted;
import com.tigtech.misslaura.shared.events.AppointmentConfirmed;
import com.tigtech.misslaura.shared.events.AppointmentRescheduled;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.shared.events.AppointmentUpdated;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Tells the rest of the app what happened to an appointment, inside the same transaction. */
@Component
class AppointmentEvents {

    private final ApplicationEventPublisher publisher;
    private final CatalogService catalog;
    private final AppointmentRules appointmentRules;
    private final AppointmentRepository appointments;

    AppointmentEvents(ApplicationEventPublisher publisher, CatalogService catalog, AppointmentRules appointmentRules,
                      AppointmentRepository appointments) {
        this.publisher = publisher;
        this.catalog = catalog;
        this.appointmentRules = appointmentRules;
        this.appointments = appointments;
    }

    void confirmed(AppointmentEntity appointment) {
        publisher.publishEvent(new AppointmentConfirmed(snapshot(appointment)));
    }

    void rescheduled(AppointmentEntity appointment, Instant previousStartAt) {
        publisher.publishEvent(new AppointmentRescheduled(snapshot(appointment), previousStartAt));
    }

    void updated(AppointmentEntity appointment) {
        publisher.publishEvent(new AppointmentUpdated(snapshot(appointment)));
    }

    void cancelled(AppointmentEntity appointment, boolean byClient) {
        publisher.publishEvent(new AppointmentCancelled(snapshot(appointment), byClient));
    }

    void completed(AppointmentEntity appointment) {
        publisher.publishEvent(new AppointmentCompleted(snapshot(appointment)));
    }

    AppointmentSnapshot snapshot(AppointmentEntity a) {
        String currency = catalog.findById(a.getServiceId()).map(ServiceView::currency).orElse("PLN");
        return new AppointmentSnapshot(a.getId(), a.getServiceName(), a.getStartAt(), a.getEndAt(), a.effectivePriceCents(),
                a.getDepositCents(), a.getPaidCents(), currency, a.getClient().getFullName(), a.getClient().getPhone(), a.getClient().getEmail(),
                a.getClientNotes(), a.getCancelToken(), a.getSource() == AppointmentSource.OWNER, content(a),
                a.getLoyaltyRewardName(), a.getLoyaltyDiscountCents());
    }

    /** What the messages need beyond the basics: the link name, price visibility, agreed price, payment, answers and the texts. */
    BookingContent content(AppointmentEntity a) {
        EffectiveBookingRules rules = appointmentRules.of(a);
        ClientGroupView group = appointmentRules.group(a);
        BookingLinkView link = appointmentRules.link(a);
        String linkName = link != null ? link.name() : group != null ? group.name() : null;
        String summary = String.join("\n", SurveyAnswerValidator.summaryLines(a.answerMap()));
        boolean first = a.getId() != null && a.getCreatedAt() != null
                && !appointments.hasEarlierBooking(a.getClient().getId(), a.getId(), a.getCreatedAt());
        return new BookingContent(linkName, rules.showPrices(), a.getAgreedPriceCents(),
                a.getPaymentMode() == null ? null : a.getPaymentMode().name(), rules.manualPaymentInstructions(),
                summary.isBlank() ? null : summary, rules.confirmationMessage(), rules.welcomeMessage(), first, a.isLoyaltyVisible(),
                a.getClient().getLanguage());
    }
}
