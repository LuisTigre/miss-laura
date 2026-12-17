package com.tigtech.misslaura.notifications.domain;

/** Which messages the owner's settings allow. */
public final class NotificationPolicy {

    private NotificationPolicy() {
    }

    public static boolean allowed(NotificationKind kind, NotificationSettings settings) {
        return switch (kind) {
            case CLIENT_CONFIRMATION, CLIENT_RESCHEDULED, CLIENT_CANCELLED -> settings.emailEnabled();
            case CLIENT_REVIEW_REQUEST -> settings.emailEnabled() && settings.reviewRequestEnabled();
            case CLIENT_REMINDER -> settings.emailEnabled() && settings.reminderEmailEnabled();
            case OWNER_NEW_BOOKING, OWNER_CANCELLED -> settings.ownerCopyEnabled();
            case CLIENT_REMINDER_SMS -> settings.reminderSmsEnabled();
            case CALENDAR_UPSERT, CALENDAR_DELETE -> settings.calendarSyncEnabled();
            case OWNER_TEST, OWNER_TEST_SMS -> true;
        };
    }
}
