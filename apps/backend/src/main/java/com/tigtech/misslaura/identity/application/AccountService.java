package com.tigtech.misslaura.identity.application;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.domain.Languages;
import com.tigtech.misslaura.shared.events.PasswordResetRequested;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The owner's own sign-in: the first password, chosen from the invitation link, and a new one when she forgets it.
 * Nobody else ever sees or sends her password.
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    static final int MIN_PASSWORD = 8;
    static final int MAX_PASSWORD = 72;
    static final Duration RESET_PAUSE = Duration.ofMinutes(1);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final TenantAdminService tenants;
    private final AuthAccounts accounts;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final String publicUrl;
    private final Map<String, Instant> lastReset = new ConcurrentHashMap<>();

    public AccountService(TenantAdminService tenants, AuthAccounts accounts, ApplicationEventPublisher events, Clock clock,
                          @Value("${app.public-url:http://localhost:5175}") String publicUrl) {
        this.tenants = tenants;
        this.accounts = accounts;
        this.events = events;
        this.clock = clock;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    /**
     * Makes the invited person's account with the password she chose and makes her the owner of the business. The
     * invitation link reached her email, so the address counts as confirmed. Returns the email to sign in with.
     */
    public String startWithPassword(String inviteToken, String password) {
        checkPassword(password);
        TenantAdminService.Invitation invitation = tenants.invitationDetails(inviteToken);
        if (!accounts.configured()) {
            throw ApplicationException.unavailable("Accounts cannot be made on this server yet. Use Google instead.");
        }
        UUID userId;
        try {
            userId = accounts.createConfirmedAccount(invitation.email(), password);
        } catch (AuthAccounts.AccountExistsException e) {
            throw ApplicationException.conflict("There is already an account with this email. Sign in with it to accept the invitation.");
        }
        tenants.accept(inviteToken, userId, invitation.email());
        return invitation.email();
    }

    /**
     * Emails a link to choose a new password, in the given language. It says nothing about whether the account exists,
     * and sends at most one email a minute to the same address.
     */
    public void requestPasswordReset(String email, String language) {
        String clean = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(clean).matches() || clean.length() > 255) {
            throw ApplicationException.badRequest("Enter a valid email address.");
        }
        Instant now = clock.instant();
        Instant last = lastReset.get(clean);
        if (last != null && last.plus(RESET_PAUSE).isAfter(now)) {
            return;
        }
        lastReset.put(clean, now);
        if (!accounts.configured()) {
            log.info("Accounts are not set up; no password reset email was sent.");
            return;
        }
        String lang = Languages.supportedOrNull(language) == null ? "en" : Languages.supportedOrNull(language);
        accounts.passwordResetCode(clean).ifPresent(code -> events.publishEvent(new PasswordResetRequested(clean,
                publicUrl + "/reset-password?code=" + URLEncoder.encode(code, StandardCharsets.UTF_8) + "&lang=" + lang, lang)));
    }

    static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw ApplicationException.badRequest("Use at least 8 characters for the password.");
        }
        if (password.length() > MAX_PASSWORD) {
            throw ApplicationException.badRequest("Use at most 72 characters for the password.");
        }
    }
}
