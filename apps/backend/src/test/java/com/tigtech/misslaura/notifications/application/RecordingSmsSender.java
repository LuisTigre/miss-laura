package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.SmsMessage;
import com.tigtech.misslaura.notifications.domain.SmsSender;

import java.util.ArrayList;
import java.util.List;

/** A text message provider for tests: remembers what it was given and can be told to fail. */
public class RecordingSmsSender implements SmsSender {

    public final List<SmsMessage> sent = new ArrayList<>();
    public boolean configured = true;
    public DeliveryException failure;

    public void reset() {
        sent.clear();
        configured = true;
        failure = null;
    }

    @Override
    public boolean configured() {
        return configured;
    }

    @Override
    public void send(SmsMessage message) {
        if (failure != null) {
            throw failure;
        }
        sent.add(message);
    }
}
