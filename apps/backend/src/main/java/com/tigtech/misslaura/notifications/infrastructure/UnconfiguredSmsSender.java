package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.SmsMessage;
import com.tigtech.misslaura.notifications.domain.SmsSender;

/** Stands in until SMSAPI_TOKEN is set, so the app runs without a text message account. */
public class UnconfiguredSmsSender implements SmsSender {

    @Override
    public boolean configured() {
        return false;
    }

    @Override
    public void send(SmsMessage message) {
        throw new DeliveryException("Text messages are not set up: SMSAPI_TOKEN is missing.", true);
    }
}
