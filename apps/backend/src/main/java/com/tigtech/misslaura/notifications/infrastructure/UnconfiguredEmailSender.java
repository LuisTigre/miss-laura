package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailMessage;
import com.tigtech.misslaura.notifications.domain.EmailSender;

/** Stands in until RESEND_API_KEY is set, so the app runs without an email account. */
public class UnconfiguredEmailSender implements EmailSender {

    @Override
    public boolean configured() {
        return false;
    }

    @Override
    public void send(EmailMessage message) {
        throw new DeliveryException("Email is not set up: RESEND_API_KEY is missing.", true);
    }
}
