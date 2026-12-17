package com.tigtech.misslaura.notifications.domain;

/** Port for the owner's calendar (Google Calendar). */
public interface CalendarGateway {

    /** False when no calendar is connected; sync messages are then skipped instead of failing. */
    boolean configured();

    /** The address the owner has to share her calendar with, or null when it is not known. */
    String serviceAccountEmail();

    String calendarId();

    /** Creates the event, or updates it when {@code existingEventId} is given. Returns the id of the event. */
    String upsert(String existingEventId, CalendarEvent event) throws DeliveryException;

    /** Removes the event. An event that is already gone counts as removed. */
    void delete(String eventId) throws DeliveryException;

    /** Reads the calendar to prove the connection works. Returns the calendar's name. */
    String check() throws DeliveryException;
}
