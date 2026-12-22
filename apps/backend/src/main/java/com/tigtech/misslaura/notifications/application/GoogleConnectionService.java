package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.CalendarEvent;
import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.NotificationSettings;
import com.tigtech.misslaura.notifications.infrastructure.GoogleCalendarGateway;
import com.tigtech.misslaura.notifications.infrastructure.GoogleConnectionEntity;
import com.tigtech.misslaura.notifications.infrastructure.GoogleConnectionRepository;
import com.tigtech.misslaura.notifications.infrastructure.GoogleOAuthClient;
import com.tigtech.misslaura.notifications.infrastructure.GoogleOAuthProperties;
import com.tigtech.misslaura.notifications.infrastructure.OwnCalendarFactory;
import com.tigtech.misslaura.notifications.infrastructure.TokenCipher;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A business's own Google Calendar: the owner connects their Google account once (OAuth), the encrypted refresh token is
 * kept, and calendar changes are then written with short-lived access tokens made from it, also in the background.
 */
@Service
public class GoogleConnectionService {

    private static final Logger log = LoggerFactory.getLogger(GoogleConnectionService.class);
    private static final long STATE_SECONDS = 600;
    private static final long EXPIRY_MARGIN_SECONDS = 60;
    static final String RECONNECT = "Google Calendar needs to be connected again: open Settings › Notifications and press Reconnect.";

    public record Status(boolean available, boolean connected, boolean needsReconnect, String email, String calendarId, String calendarName,
                         String lastError) {
    }

    /** Where the callback sends the owner back to, with what happened. */
    public record Outcome(boolean ok, String reason) {
    }

    private record CachedToken(String token, Instant expiresAt, String forRefreshToken) {
    }

    private final GoogleOAuthProperties properties;
    private final GoogleOAuthClient google;
    private final GoogleConnectionRepository connections;
    private final NotificationSettingsService settings;
    private final OwnCalendarFactory calendarFactory;
    private final TransactionTemplate separately;
    private final Clock clock;
    private final Map<UUID, CachedToken> accessTokens = new ConcurrentHashMap<>();
    private volatile TokenCipher cipher;

    public GoogleConnectionService(GoogleOAuthProperties properties, GoogleOAuthClient google, GoogleConnectionRepository connections,
                                   NotificationSettingsService settings, OwnCalendarFactory calendarFactory,
                                   PlatformTransactionManager transactions, Clock clock) {
        this.properties = properties;
        this.google = google;
        this.connections = connections;
        this.settings = settings;
        this.calendarFactory = calendarFactory;
        this.separately = new TransactionTemplate(transactions);
        this.separately.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    /** True when the server has a Google OAuth client, so owners can connect their own calendar. */
    public boolean available() {
        return properties.configured();
    }

    @Transactional(readOnly = true)
    public Status status() {
        Optional<GoogleConnectionEntity> c = connections.findFirstBy();
        return c.map(e -> new Status(available(), true, e.isNeedsReconnect(), e.getGoogleEmail(), e.getCalendarId(),
                        e.getCalendarName(), e.getLastError()))
                .orElseGet(() -> new Status(available(), false, false, null, null, null, null));
    }

    /** The Google consent page for the current business. The signed state brings the answer back to the same business. */
    public String startUrl() {
        requireAvailable();
        UUID tenant = TenantContext.business().orElseThrow(() -> ApplicationException.forbidden("No business is selected."));
        String payload = tenant + ":" + clock.instant().plusSeconds(STATE_SECONDS).getEpochSecond() + ":" + UUID.randomUUID();
        String hint = connections.findFirstBy().map(GoogleConnectionEntity::getGoogleEmail).orElse(null);
        return google.authorizationUrl(cipher().sign(payload), hint);
    }

    /** The business the state was made for, or empty when it is forged or too old. */
    public Optional<UUID> tenantOf(String state) {
        if (!available()) {
            return Optional.empty();
        }
        String payload = cipher().verify(state);
        if (payload == null) {
            return Optional.empty();
        }
        String[] parts = payload.split(":");
        try {
            if (parts.length != 3 || Long.parseLong(parts[1]) < clock.instant().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(UUID.fromString(parts[0]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Finishes the connection inside the business from the state. Turns calendar sync on. */
    @Transactional
    public Outcome complete(String code) {
        GoogleOAuthClient.Grant grant;
        try {
            grant = google.exchange(code);
        } catch (DeliveryException e) {
            log.warn("Google Calendar connection failed: {}", e.getMessage());
            return new Outcome(false, "exchange");
        }
        if (!grant.grantedScopes().contains(GoogleOAuthClient.CALENDAR_SCOPE)) {
            google.revoke(grant.refreshToken());
            return new Outcome(false, "calendar_permission");
        }
        Instant now = clock.instant();
        GoogleConnectionEntity c = connections.findFirstBy().orElseGet(() -> new GoogleConnectionEntity(UUID.randomUUID(), now));
        boolean sameAccount = grant.email() != null && grant.email().equalsIgnoreCase(c.getGoogleEmail());
        c.setGoogleEmail(grant.email() == null || grant.email().isBlank() ? "Google account" : grant.email());
        c.setRefreshToken(cipher().encrypt(grant.refreshToken()));
        if (!sameAccount) {
            c.setCalendarId("primary");
            c.setCalendarName(null);
        }
        c.setNeedsReconnect(false);
        c.setLastError(null);
        c.setUpdatedAt(now);
        connections.save(c);
        TenantContext.business().ifPresent(t -> accessTokens.put(t, new CachedToken(grant.accessToken(), now.plusSeconds(grant.expiresInSeconds()), grant.refreshToken())));
        NotificationSettings s = settings.get();
        if (!s.calendarSyncEnabled()) {
            settings.update(new NotificationSettings(s.ownerEmail(), s.emailEnabled(), s.ownerCopyEnabled(), s.reminderEmailEnabled(),
                    s.reminderHours(), s.reminderSmsEnabled(), true, s.reviewRequestEnabled()));
        }
        return new Outcome(true, null);
    }

    /** The owner's calendars that can take events. */
    @Transactional
    public List<GoogleOAuthClient.GoogleCalendar> calendars() {
        GoogleConnectionEntity c = requireConnection();
        try {
            return google.calendars(accessToken(c));
        } catch (DeliveryException e) {
            throw ApplicationException.unavailable(e.getMessage());
        }
    }

    @Transactional
    public Status chooseCalendar(String calendarId, String calendarName) {
        GoogleConnectionEntity c = requireConnection();
        if (calendarId == null || calendarId.isBlank() || calendarId.length() > 300) {
            throw ApplicationException.badRequest("Choose a calendar.");
        }
        c.setCalendarId(calendarId.trim());
        c.setCalendarName(calendarName == null || calendarName.isBlank() ? null : calendarName.trim().substring(0, Math.min(300, calendarName.trim().length())));
        c.setUpdatedAt(clock.instant());
        connections.save(c);
        return status();
    }

    /** Forgets the connection and asks Google to drop the permission too. */
    @Transactional
    public void disconnect() {
        connections.findFirstBy().ifPresent(c -> {
            try {
                google.revoke(cipher().decrypt(c.getRefreshToken()));
            } catch (IllegalArgumentException ignored) {
                // The token cannot be read with the current key; forgetting it is all that is left to do.
            }
            connections.delete(c);
        });
        TenantContext.business().ifPresent(accessTokens::remove);
    }

    /** The gateway for the current business's own calendar, when its owner connected one. */
    Optional<CalendarGateway> ownGateway() {
        if (!available() || TenantContext.business().isEmpty()) {
            return Optional.empty();
        }
        Optional<GoogleConnectionEntity> found = connections.findFirstBy();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        GoogleConnectionEntity c = found.get();
        if (c.isNeedsReconnect()) {
            return Optional.of(new NeedsReconnect());
        }
        UUID tenant = c.getTenantId();
        String encrypted = c.getRefreshToken();
        return Optional.of(calendarFactory.create(c.getCalendarId(), new GoogleCalendarGateway.AccessTokenSource() {
            @Override
            public String token() {
                return accessToken(tenant, encrypted);
            }

            @Override
            public void invalidate() {
                accessTokens.remove(tenant);
            }
        }));
    }

    private String accessToken(GoogleConnectionEntity c) {
        return accessToken(c.getTenantId(), c.getRefreshToken());
    }

    private String accessToken(UUID tenant, String encryptedRefreshToken) {
        String refreshToken;
        try {
            refreshToken = cipher().decrypt(encryptedRefreshToken);
        } catch (IllegalArgumentException e) {
            markNeedsReconnect(tenant, "The saved Google permission cannot be read with the server's current key.");
            throw new DeliveryException(RECONNECT, true);
        }
        Instant now = clock.instant();
        CachedToken cached = accessTokens.get(tenant);
        if (cached != null && cached.forRefreshToken().equals(refreshToken) && cached.expiresAt().minusSeconds(EXPIRY_MARGIN_SECONDS).isAfter(now)) {
            return cached.token();
        }
        try {
            GoogleOAuthClient.AccessToken fresh = google.refresh(refreshToken);
            accessTokens.put(tenant, new CachedToken(fresh.token(), now.plusSeconds(fresh.expiresInSeconds()), refreshToken));
            return fresh.token();
        } catch (GoogleOAuthClient.RevokedException e) {
            markNeedsReconnect(tenant, e.getMessage());
            throw new DeliveryException(RECONNECT, true);
        }
    }

    /** In its own transaction, so it stays even when the work that found out is rolled back. */
    private void markNeedsReconnect(UUID tenant, String why) {
        accessTokens.remove(tenant);
        TenantContext.run(tenant, () -> separately.executeWithoutResult(tx -> connections.findFirstBy().ifPresent(c -> {
            c.setNeedsReconnect(true);
            c.setLastError(why.length() > 500 ? why.substring(0, 500) : why);
            c.setUpdatedAt(clock.instant());
            connections.save(c);
        })));
    }

    private GoogleConnectionEntity requireConnection() {
        requireAvailable();
        return connections.findFirstBy().orElseThrow(() -> ApplicationException.conflict("Connect Google Calendar first."));
    }

    private void requireAvailable() {
        if (!available()) {
            throw ApplicationException.unavailable("Google Calendar connection is not set up on the server yet.");
        }
    }

    private TokenCipher cipher() {
        TokenCipher c = cipher;
        if (c == null) {
            c = TokenCipher.fromBase64(properties.encryptionKey());
            cipher = c;
        }
        return c;
    }

    /** Stands in while the owner has to reconnect: every change fails with a clear message instead of going nowhere. */
    private static final class NeedsReconnect implements CalendarGateway {
        @Override
        public boolean configured() {
            return true;
        }

        @Override
        public String serviceAccountEmail() {
            return null;
        }

        @Override
        public String calendarId() {
            return null;
        }

        @Override
        public String upsert(String existingEventId, CalendarEvent event) {
            throw new DeliveryException(RECONNECT, true);
        }

        @Override
        public void delete(String eventId) {
            throw new DeliveryException(RECONNECT, true);
        }

        @Override
        public String check() {
            throw new DeliveryException(RECONNECT, true);
        }
    }
}
