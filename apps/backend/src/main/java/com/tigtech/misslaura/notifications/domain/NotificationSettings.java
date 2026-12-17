package com.tigtech.misslaura.notifications.domain;

/** What the owner chose to be sent. {@code ownerEmail} may be empty: then nothing goes to the owner. */
public record NotificationSettings(
        String ownerEmail,
        boolean emailEnabled,
        boolean ownerCopyEnabled,
        boolean reminderEmailEnabled,
        int reminderHours
) {
}
