package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.DeliveryException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A calendar for tests: keeps the events it was given by id and can be told to fail. */
public class RecordingCalendarGateway implements CalendarGateway {

    public final Map<String, CalendarEvent> events = new LinkedHashMap<>();
    public final List<String> calls = new ArrayList<>();
    public boolean configured = true;
    public DeliveryException failure;
    private int counter;

    public void reset() {
        events.clear();
        calls.clear();
        configured = true;
        failure = null;
        counter = 0;
    }

    @Override
    public boolean configured() {
        return configured;
    }

    @Override
    public String serviceAccountEmail() {
        return configured ? "sync@miss-laura.iam.gserviceaccount.com" : null;
    }

    @Override
    public String calendarId() {
        return configured ? "laura@example.com" : null;
    }

    @Override
    public String upsert(String existingEventId, CalendarEvent event) {
        if (failure != null) {
            throw failure;
        }
        String id = existingEventId != null && events.containsKey(existingEventId) ? existingEventId : "evt-" + (++counter) + "-" + UUID.randomUUID().toString().substring(0, 4);
        calls.add((existingEventId == null ? "create " : "update ") + id);
        events.put(id, event);
        return id;
    }

    @Override
    public void delete(String eventId) {
        if (failure != null) {
            throw failure;
        }
        calls.add("delete " + eventId);
        events.remove(eventId);
    }

    @Override
    public String check() {
        if (failure != null) {
            throw failure;
        }
        return "Laura";
    }
}
