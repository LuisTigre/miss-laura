package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.domain.DeliveryException;
import com.tigtech.misslaura.notifications.domain.EmailMessage;
import com.tigtech.misslaura.notifications.domain.EmailSender;

import java.util.ArrayList;
import java.util.List;

/** An email provider for tests: remembers what it was given and can be told to fail. */
public class RecordingEmailSender implements EmailSender {

    public final List<EmailMessage> sent = new ArrayList<>();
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
    public void send(EmailMessage message) {
        if (failure != null) {
            throw failure;
        }
        sent.add(message);
    }
}
