package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.CalendarGateway;

/** Makes the gateway for a business's own connected Google calendar. Tests replace it to avoid calling Google. */
public interface OwnCalendarFactory {

    CalendarGateway create(String calendarId, GoogleCalendarGateway.AccessTokenSource tokens);
}
