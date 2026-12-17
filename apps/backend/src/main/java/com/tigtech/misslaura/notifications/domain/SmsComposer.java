package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;

import java.text.Normalizer;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Writes the text messages. Kept in plain ASCII so one message stays one 160-character segment. */
public final class SmsComposer {

    private SmsComposer() {
    }

    public static SmsMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to) {
        String text = switch (kind) {
            case CLIENT_REMINDER_SMS -> {
                DateTimeFormatter format = DateTimeFormatter.ofPattern("EEE d MMM 'at' HH:mm", Locale.ENGLISH).withZone(b.zone());
                yield b.name() + ": reminder of your " + a.displayName() + " appointment on " + format.format(a.startAt())
                        + ". Change or cancel: " + b.publicUrl() + "/cancel/" + a.cancelToken();
            }
            case OWNER_TEST_SMS -> b.name() + ": this is a test text message. SMS reminders are connected.";
            default -> throw new IllegalArgumentException(kind + " is not a text message");
        };
        return new SmsMessage(to, ascii(text));
    }

    static String ascii(String text) {
        String folded = text.replace('ł', 'l').replace('Ł', 'L');
        return Normalizer.normalize(folded, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "");
    }
}
