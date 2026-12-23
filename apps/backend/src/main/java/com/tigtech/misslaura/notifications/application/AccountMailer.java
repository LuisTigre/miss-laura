package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.AccountEmails;
import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailSender;
import com.tigtech.misslaura.shared.events.OwnerInvited;
import com.tigtech.misslaura.shared.events.PasswordResetRequested;
import com.tigtech.misslaura.shared.events.SignupRequested;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Emails about the owner's own account: the welcome with the link to choose her password, and the link to choose a
 * new one. Sent at once, in her language.
 */
@Component
class AccountMailer {

    private static final Logger log = LoggerFactory.getLogger(AccountMailer.class);

    private final EmailSender email;
    private final String app;

    AccountMailer(EmailSender email, @Value("${app.platform-name:Miss Laura}") String app) {
        this.email = email;
        this.app = app;
    }

    @EventListener
    void onOwnerInvited(OwnerInvited invite) {
        if (!email.configured()) {
            log.info("Email is not set up; the invitation for {} was not sent. Its link: {}", invite.businessName(), invite.acceptUrl());
            return;
        }
        try {
            email.send(AccountEmails.welcome(app, invite.businessName(), invite.email(), invite.acceptUrl(), invite.expiresAt(), invite.language()));
        } catch (DeliveryException e) {
            log.warn("Could not email the invitation for {}: {}", invite.businessName(), e.getMessage());
        }
    }

    @EventListener
    void onPasswordReset(PasswordResetRequested reset) {
        if (!email.configured()) {
            log.info("Email is not set up; the password reset email was not sent.");
            return;
        }
        try {
            email.send(AccountEmails.passwordReset(app, reset.email(), reset.resetUrl(), reset.language()));
        } catch (DeliveryException e) {
            log.warn("Could not email a password reset link: {}", e.getMessage());
        }
    }

    @EventListener
    void onSignupRequested(SignupRequested request) {
        if (!email.configured()) {
            log.info("Email is not set up; the request to join from {} was stored but no email went out.", request.businessName());
            return;
        }
        try {
            email.send(AccountEmails.signupThanks(app, request.name(), request.businessName(), request.email(), request.language()));
        } catch (DeliveryException e) {
            log.warn("Could not thank {} for the request to join: {}", request.businessName(), e.getMessage());
        }
        for (String admin : request.adminEmails()) {
            try {
                email.send(AccountEmails.signupNotice(app, admin, request.name(), request.businessName(), request.businessType(),
                        request.email(), request.phone(), request.language(), request.message(), request.adminUrl()));
            } catch (DeliveryException e) {
                log.warn("Could not tell an admin about the request to join from {}: {}", request.businessName(), e.getMessage());
            }
        }
    }
}
