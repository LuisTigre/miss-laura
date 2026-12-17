package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarEventComposerTest {

    private static final BusinessInfo BUSINESS = new BusinessInfo("Miss Laura", "+48 600 100 773", "@misslaura", ZoneId.of("Europe/Warsaw"),
            "https://book.example.com", "laura@example.com");

    private static AppointmentSnapshot snapshot(int deposit, int paid, String phone, String notes) {
        return new AppointmentSnapshot(UUID.randomUUID(), "Braids", Instant.parse("2027-01-05T08:00:00Z"), Instant.parse("2027-01-05T10:00:00Z"),
                30000, deposit, paid, "PLN", "Anna Kowalska", phone, "anna@example.com", notes, "tok123", false);
    }

    @Test
    void theTitleNamesTheServiceAndTheClient() {
        CalendarEvent event = CalendarEventComposer.compose(snapshot(0, 0, "+48 600 100 200", null), BUSINESS);

        assertThat(event.summary()).isEqualTo("Braids · Anna Kowalska");
        assertThat(event.zone()).isEqualTo(ZoneId.of("Europe/Warsaw"));
        assertThat(event.description()).contains("Phone: +48 600 100 200").contains("Email: anna@example.com").contains("Price: 300 zł")
                .contains("https://book.example.com/cancel/tok123").doesNotContain("Deposit").doesNotContain("Client note");
    }

    @Test
    void theDescriptionShowsTheDepositAndNotesWhenThereAreSome() {
        CalendarEvent paid = CalendarEventComposer.compose(snapshot(10000, 10000, null, "Shoulder length"), BUSINESS);
        CalendarEvent unpaid = CalendarEventComposer.compose(snapshot(10000, 0, null, null), BUSINESS);

        assertThat(paid.description()).contains("Deposit: 100 zł (paid)").contains("Client note: Shoulder length").doesNotContain("Phone");
        assertThat(unpaid.description()).contains("Deposit: 100 zł (not paid)");
    }
}
