package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailMessage;
import com.tigtech.misslaura.notifications.domain.EmailSender;
import com.tigtech.misslaura.shared.events.OwnerInvited;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Emails the invitation to run a business. Sent at once: the admin sees straight away if it could not go out. */
@Component
class OwnerInviteMailer {

    private static final Logger log = LoggerFactory.getLogger(OwnerInviteMailer.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).withZone(ZoneId.of("Europe/Warsaw"));

    private final EmailSender email;

    OwnerInviteMailer(EmailSender email) {
        this.email = email;
    }

    @EventListener
    void onOwnerInvited(OwnerInvited invite) {
        if (!email.configured()) {
            log.info("Email is not set up; the invitation for {} was not sent. Its link: {}", invite.businessName(), invite.acceptUrl());
            return;
        }
        String name = HtmlUtils.htmlEscape(invite.businessName());
        String url = HtmlUtils.htmlEscape(invite.acceptUrl());
        String until = DAY.format(invite.expiresAt());
        String html = """
                <p>Hello,</p>
                <p>You have been invited to run the online booking of <strong>%s</strong>.</p>
                <p><a href="%s">Accept the invitation</a></p>
                <p>Sign in with this email address (%s). The link works until %s.</p>
                """.formatted(name, url, HtmlUtils.htmlEscape(invite.email()), until);
        String text = """
                Hello,

                You have been invited to run the online booking of %s.

                Accept the invitation: %s

                Sign in with this email address (%s). The link works until %s.
                """.formatted(invite.businessName(), invite.acceptUrl(), invite.email(), until);
        try {
            email.send(new EmailMessage(invite.email(), "Your booking page for " + invite.businessName(), html, text, null));
        } catch (DeliveryException e) {
            log.warn("Could not email the invitation for {}: {}", invite.businessName(), e.getMessage());
        }
    }
}
