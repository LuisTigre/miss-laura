package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmsComposerTest {

    private static final BusinessInfo BUSINESS = new BusinessInfo("Miss Łaura", "+48 600 100 773", "@misslaura", ZoneId.of("Europe/Warsaw"),
            "https://book.example.com", "laura@example.com");

    private static AppointmentSnapshot snapshot() {
        return new AppointmentSnapshot(UUID.randomUUID(), "Warkocze żółte", Instant.parse("2027-01-05T08:00:00Z"), Instant.parse("2027-01-05T10:00:00Z"),
                30000, 0, 0, "PLN", "Anna Kowalska", "+48 600 100 200", null, null, "tok123", false);
    }

    @Test
    void theReminderShowsTheLocalTimeAndTheCancelLink() {
        SmsMessage sms = SmsComposer.compose(NotificationKind.CLIENT_REMINDER_SMS, snapshot(), BUSINESS, "+48600100200");

        assertThat(sms.to()).isEqualTo("+48600100200");
        assertThat(sms.text()).isEqualTo("Miss Laura: reminder of your Warkocze zolte appointment on Tue 5 Jan at 09:00. "
                + "Change or cancel: https://book.example.com/cancel/tok123");
    }

    @Test
    void theTextStaysPlainAsciiSoItFitsOneSegment() {
        SmsMessage sms = SmsComposer.compose(NotificationKind.CLIENT_REMINDER_SMS, snapshot(), BUSINESS, "+48600100200");

        assertThat(sms.text()).matches("[\\x20-\\x7E]+").hasSizeLessThanOrEqualTo(160);
    }

    @Test
    void theTestMessageNamesTheBusiness() {
        SmsMessage sms = SmsComposer.compose(NotificationKind.OWNER_TEST_SMS, snapshot(), BUSINESS, "+48600100773");

        assertThat(sms.text()).startsWith("Miss Laura:").contains("test");
    }

    @Test
    void emailKindsAreRefused() {
        assertThatThrownBy(() -> SmsComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(), BUSINESS, "+48600100200"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
