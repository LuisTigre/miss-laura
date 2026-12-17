package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationProperties;
import com.tigtech.misslaura.notifications.infrastructure.NotificationSettingsEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationSettingsRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.regex.Pattern;

@Service
public class NotificationSettingsService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final NotificationSettingsRepository repository;
    private final NotificationProperties properties;
    private final Clock clock;

    public NotificationSettingsService(NotificationSettingsRepository repository, NotificationProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public NotificationSettings get() {
        return load().toDomain();
    }

    @Transactional
    public NotificationSettings update(NotificationSettings settings) {
        String ownerEmail = settings.ownerEmail() == null ? null : settings.ownerEmail().trim();
        if (ownerEmail != null && ownerEmail.isEmpty()) {
            ownerEmail = null;
        }
        if (ownerEmail != null && !EMAIL.matcher(ownerEmail).matches()) {
            throw ApplicationException.badRequest("Enter a valid email address.");
        }
        if (settings.reminderHours() < 1 || settings.reminderHours() > 168) {
            throw ApplicationException.badRequest("Send the reminder between 1 and 168 hours before the visit.");
        }
        NotificationSettingsEntity entity = load();
        entity.apply(new NotificationSettings(ownerEmail, settings.emailEnabled(), settings.ownerCopyEnabled(),
                settings.reminderEmailEnabled(), settings.reminderHours(), settings.reminderSmsEnabled(), settings.calendarSyncEnabled(), settings.reviewRequestEnabled()), clock.instant());
        return repository.save(entity).toDomain();
    }

    /** The address that gets owner copies: the one typed into settings, else OWNER_EMAIL from the environment. */
    public String effectiveOwnerEmail(NotificationSettings settings) {
        if (settings.ownerEmail() != null && !settings.ownerEmail().isBlank()) {
            return settings.ownerEmail();
        }
        return properties.fallbackOwnerEmail().isEmpty() ? null : properties.fallbackOwnerEmail();
    }

    private NotificationSettingsEntity load() {
        return repository.findFirstBy().orElseGet(() -> repository.save(new NotificationSettingsEntity()));
    }
}
