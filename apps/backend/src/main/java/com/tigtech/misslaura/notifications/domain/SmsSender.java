package com.tigtech.misslaura.notifications.domain;

/** Port for the text message provider (SMSAPI). */
public interface SmsSender {

    /** False when no provider is set up; messages are then skipped instead of failing. */
    boolean configured();

    void send(SmsMessage message) throws DeliveryException;
}
