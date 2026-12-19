package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.notifications.domain.BusinessInfo;
import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.CalendarEventComposer;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.NotificationKind;
import com.tigtech.misslaura.notifications.infrastructure.CalendarEventEntity;
import com.tigtech.misslaura.notifications.infrastructure.CalendarEventRepository;
import com.tigtech.misslaura.notifications.infrastructure.NotificationEntity;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;

/** Carries out one queued calendar change and keeps track of which event belongs to which appointment. */
@Component
class CalendarDelivery {

    private final CalendarGateway gateway;
    private final TenantDirectory tenants;
    private final CalendarEventRepository events;
    private final Clock clock;

    CalendarDelivery(CalendarGateway gateway, TenantDirectory tenants, CalendarEventRepository events, Clock clock) {
        this.gateway = gateway;
        this.tenants = tenants;
        this.events = events;
        this.clock = clock;
    }

    /** The Google Calendar on the server is the first business's; the others have none for now. */
    boolean configured() {
        return gateway.configured() && tenants.currentIsLegacy();
    }

    /** Returns why nothing had to be done, or null when the calendar was changed. */
    String deliver(NotificationEntity n, BusinessInfo business) {
        Optional<CalendarEventEntity> known = events.findById(n.getAppointmentId());
        if (n.getKind() == NotificationKind.CALENDAR_DELETE) {
            if (known.isEmpty()) {
                return "This appointment was never added to the calendar.";
            }
            gateway.delete(known.get().getEventId());
            events.delete(known.get());
            return null;
        }
        CalendarEvent event = CalendarEventComposer.compose(n.snapshot(), business);
        String eventId = gateway.upsert(known.map(CalendarEventEntity::getEventId).orElse(null), event);
        CalendarEventEntity mapping = known.orElseGet(() -> new CalendarEventEntity(n.getAppointmentId(), eventId, clock.instant()));
        mapping.setEventId(eventId);
        mapping.setSyncedAt(clock.instant());
        events.save(mapping);
        return null;
    }
}
