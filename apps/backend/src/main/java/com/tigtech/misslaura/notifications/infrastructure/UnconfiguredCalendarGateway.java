package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.DeliveryException;

/** Stands in until the Google service account is set, so the app runs without a Google account. */
public class UnconfiguredCalendarGateway implements CalendarGateway {

    private static final String MISSING = "Google Calendar is not set up: GOOGLE_SERVICE_ACCOUNT_JSON and GOOGLE_CALENDAR_ID are needed.";

    @Override
    public boolean configured() {
        return false;
    }

    @Override
    public String serviceAccountEmail() {
        return null;
    }

    @Override
    public String calendarId() {
        return null;
    }

    @Override
    public String upsert(String existingEventId, CalendarEvent event) {
        throw new DeliveryException(MISSING, true);
    }

    @Override
    public void delete(String eventId) {
        throw new DeliveryException(MISSING, true);
    }

    @Override
    public String check() {
        throw new DeliveryException(MISSING, true);
    }
}
