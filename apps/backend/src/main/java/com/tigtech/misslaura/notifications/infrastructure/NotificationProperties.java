package com.tigtech.misslaura.notifications.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Deployment settings for messages, all from environment variables. */
@Component
public class NotificationProperties {

    private final String publicUrl;
    private final String fallbackOwnerEmail;
    private final boolean dispatcherEnabled;

    public NotificationProperties(@Value("${app.public-url:http://localhost:5175}") String publicUrl,
                                  @Value("${app.notifications.owner-email:}") String fallbackOwnerEmail,
                                  @Value("${app.notifications.dispatcher-enabled:true}") boolean dispatcherEnabled) {
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
        this.fallbackOwnerEmail = fallbackOwnerEmail == null ? "" : fallbackOwnerEmail.trim();
        this.dispatcherEnabled = dispatcherEnabled;
    }

    public String publicUrl() {
        return publicUrl;
    }

    /** Used when the owner has not typed an address into the settings screen. */
    public String fallbackOwnerEmail() {
        return fallbackOwnerEmail;
    }

    public boolean dispatcherEnabled() {
        return dispatcherEnabled;
    }
}
