package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentSource;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.shared.events.AppointmentCancelled;
import com.tigtech.misslaura.shared.events.AppointmentCompleted;
import com.tigtech.misslaura.shared.events.AppointmentConfirmed;
import com.tigtech.misslaura.shared.events.AppointmentRescheduled;
import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Tells the rest of the app what happened to an appointment, inside the same transaction. */
@Component
class AppointmentEvents {

    private final ApplicationEventPublisher publisher;
    private final CatalogService catalog;

    AppointmentEvents(ApplicationEventPublisher publisher, CatalogService catalog) {
        this.publisher = publisher;
        this.catalog = catalog;
    }

    void confirmed(AppointmentEntity appointment) {
        publisher.publishEvent(new AppointmentConfirmed(snapshot(appointment)));
    }

    void rescheduled(AppointmentEntity appointment, Instant previousStartAt) {
        publisher.publishEvent(new AppointmentRescheduled(snapshot(appointment), previousStartAt));
    }

    void cancelled(AppointmentEntity appointment, boolean byClient) {
        publisher.publishEvent(new AppointmentCancelled(snapshot(appointment), byClient));
    }

    void completed(AppointmentEntity appointment) {
        publisher.publishEvent(new AppointmentCompleted(snapshot(appointment)));
    }

    AppointmentSnapshot snapshot(AppointmentEntity a) {
        String currency = catalog.findById(a.getServiceId()).map(ServiceView::currency).orElse("PLN");
        return new AppointmentSnapshot(a.getId(), a.getServiceName(), a.getStartAt(), a.getEndAt(), a.getPriceCents(),
                a.getDepositCents(), a.getPaidCents(), currency, a.getClient().getFullName(), a.getClient().getPhone(), a.getClient().getEmail(),
                a.getClientNotes(), a.getCancelToken(), a.getSource() == AppointmentSource.OWNER);
    }
}
