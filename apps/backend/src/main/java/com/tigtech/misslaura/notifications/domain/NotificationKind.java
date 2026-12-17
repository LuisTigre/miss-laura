package com.tigtech.misslaura.notifications.domain;

/** Every message the app sends on its own. CLIENT_* go to the client, OWNER_* to Miss Laura. */
public enum NotificationKind {
    CLIENT_CONFIRMATION(Channel.EMAIL),
    OWNER_NEW_BOOKING(Channel.EMAIL),
    CLIENT_REMINDER(Channel.EMAIL),
    CLIENT_RESCHEDULED(Channel.EMAIL),
    CLIENT_CANCELLED(Channel.EMAIL),
    CLIENT_REVIEW_REQUEST(Channel.EMAIL),
    OWNER_CANCELLED(Channel.EMAIL),
    OWNER_TEST(Channel.EMAIL),
    CLIENT_REMINDER_SMS(Channel.SMS),
    OWNER_TEST_SMS(Channel.SMS),
    CALENDAR_UPSERT(Channel.CALENDAR),
    CALENDAR_DELETE(Channel.CALENDAR);

    private final Channel channel;

    NotificationKind(Channel channel) {
        this.channel = channel;
    }

    public Channel channel() {
        return channel;
    }

    /** Reminders are sent ahead of time and must be dropped when the appointment moves or is cancelled. */
    public boolean isReminder() {
        return this == CLIENT_REMINDER || this == CLIENT_REMINDER_SMS;
    }
}
