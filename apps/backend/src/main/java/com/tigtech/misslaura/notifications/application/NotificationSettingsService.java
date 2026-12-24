package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.shared.domain.Languages;
import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.NotificationProperties;
import com.tigtech.misslaura.notifications.infrastructure.NotificationSettingsEntity;
import com.tigtech.misslaura.notifications.infrastructure.NotificationSettingsRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.regex.Pattern;

@Service
public class NotificationSettingsService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final NotificationSettingsRepository repository;
    private final NotificationProperties properties;
    private final TenantDirectory tenants;
    private final Clock clock;

    public NotificationSettingsService(NotificationSettingsRepository repository, NotificationProperties properties, TenantDirectory tenants, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.tenants = tenants;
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

    /**
     * The address that gets owner copies: the one typed into settings, else OWNER_EMAIL from the environment for the
     * first business, else, for the other businesses, the email their owner signs in with.
     */
    public String effectiveOwnerEmail(NotificationSettings settings) {
        if (settings.ownerEmail() != null && !settings.ownerEmail().isBlank()) {
            return settings.ownerEmail();
        }
        if (tenants.currentIsLegacy()) {
            return properties.fallbackOwnerEmail().isEmpty() ? null : properties.fallbackOwnerEmail();
        }
        return TenantContext.business().flatMap(id -> tenants.ownerEmails(id).stream().findFirst()).orElse(null);
    }

    /** The language for the owner's own emails: the one she last used in her panel, else English. */
    @Transactional
    public String ownerLanguage() {
        String language = load().getOwnerLanguage();
        return language == null ? "en" : language;
    }

    /** Remembers the language the owner uses in her panel. An unknown language is refused. */
    @Transactional
    public String setOwnerLanguage(String language) {
        String supported = Languages.supportedOrNull(language);
        if (supported == null) {
            throw ApplicationException.badRequest("Choose English, Portuguese or Polish.");
        }
        NotificationSettingsEntity entity = load();
        if (!supported.equals(entity.getOwnerLanguage())) {
            entity.setOwnerLanguage(supported, clock.instant());
            repository.save(entity);
        }
        return supported;
    }

    private NotificationSettingsEntity load() {
        return repository.findFirstBy().orElseGet(() -> TenantContext.business().isPresent() ? repository.save(new NotificationSettingsEntity()) : new NotificationSettingsEntity());
    }
}
