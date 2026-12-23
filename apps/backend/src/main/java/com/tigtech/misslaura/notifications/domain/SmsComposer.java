package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;

import java.text.Normalizer;
import java.time.format.DateTimeFormatter;

/** Writes the text messages. Kept in plain ASCII so one message stays one 160-character segment. */
public final class SmsComposer {

    private SmsComposer() {
    }

    public static SmsMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to) {
        return compose(kind, a, b, to, MessageTexts.DEFAULT);
    }

    /** As above, written in {@code language} ("en", "pt" or "pl"; anything else gives English). */
    public static SmsMessage compose(NotificationKind kind, AppointmentSnapshot a, BusinessInfo b, String to, String language) {
        MessageTexts m = MessageTexts.of(language);
        String text = switch (kind) {
            case CLIENT_REMINDER_SMS -> {
                DateTimeFormatter format = DateTimeFormatter.ofPattern(m.t("date.sms"), m.locale()).withZone(b.zone());
                yield m.t("sms.reminder", "business", b.name(), "name", a.displayName(), "when", format.format(a.startAt()),
                        "url", b.publicUrl() + "/cancel/" + a.cancelToken());
            }
            case OWNER_TEST_SMS -> m.t("sms.test", "business", b.name());
            default -> throw new IllegalArgumentException(kind + " is not a text message");
        };
        return new SmsMessage(to, ascii(text));
    }

    static String ascii(String text) {
        String folded = text.replace('ł', 'l').replace('Ł', 'L');
        return Normalizer.normalize(folded, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "");
    }
}
