package com.tigtech.misslaura.notifications.domain;

/** Port for the email provider (Resend). */
public interface EmailSender {

    /** False when no provider is set up; messages are then skipped instead of failing. */
    boolean configured();

    void send(EmailMessage message) throws DeliveryException;
}
