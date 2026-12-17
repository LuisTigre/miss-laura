package com.tigtech.misslaura.notifications.domain;

/**
 * What the owner chose to be sent. {@code ownerEmail} may be empty: then nothing goes to the owner.
 * Text message reminders cost money per message and Google Calendar sync needs an account, so both start switched off.
 */
public record NotificationSettings(
        String ownerEmail,
        boolean emailEnabled,
        boolean ownerCopyEnabled,
        boolean reminderEmailEnabled,
        int reminderHours,
        boolean reminderSmsEnabled,
        boolean calendarSyncEnabled
) {

    public NotificationSettings(String ownerEmail, boolean emailEnabled, boolean ownerCopyEnabled,
                                boolean reminderEmailEnabled, int reminderHours, boolean reminderSmsEnabled) {
        this(ownerEmail, emailEnabled, ownerCopyEnabled, reminderEmailEnabled, reminderHours, reminderSmsEnabled, false);
    }

    public NotificationSettings(String ownerEmail, boolean emailEnabled, boolean ownerCopyEnabled,
                                boolean reminderEmailEnabled, int reminderHours) {
        this(ownerEmail, emailEnabled, ownerCopyEnabled, reminderEmailEnabled, reminderHours, false, false);
    }
}
