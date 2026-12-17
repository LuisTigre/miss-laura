package com.tigtech.misslaura.notifications.domain;

/**
 * What the owner chose to be sent. {@code ownerEmail} may be empty: then nothing goes to the owner.
 * Text message reminders cost money per message, so they are off until the owner turns them on.
 */
public record NotificationSettings(
        String ownerEmail,
        boolean emailEnabled,
        boolean ownerCopyEnabled,
        boolean reminderEmailEnabled,
        int reminderHours,
        boolean reminderSmsEnabled
) {

    public NotificationSettings(String ownerEmail, boolean emailEnabled, boolean ownerCopyEnabled,
                                boolean reminderEmailEnabled, int reminderHours) {
        this(ownerEmail, emailEnabled, ownerCopyEnabled, reminderEmailEnabled, reminderHours, false);
    }
}
