package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MessageLanguageTest {

    private static final BusinessInfo BUSINESS = new BusinessInfo("Miss Laura", "+48 600 000 000", "@misslaura",
            ZoneId.of("Europe/Warsaw"), "https://laura.example", "laura@example.com", null, null, "ul. Długa 1, Poznań");

    private static AppointmentSnapshot snapshot() {
        return new AppointmentSnapshot(UUID.randomUUID(), "Braids", Instant.parse("2027-01-05T08:00:00Z"),
                Instant.parse("2027-01-05T10:00:00Z"), 30000, 0, 0, "PLN", "Anna Kowalska", "+48 600 100 200", "anna@example.com",
                null, "token123", false);
    }

    @Test
    void aConfirmationInPolishUsesPolishWordsAndDates() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(), BUSINESS, "anna@example.com", null, "pl");

        assertThat(mail.subject()).startsWith("Twoja wizyta jest potwierdzona: Braids");
        assertThat(mail.text()).contains("Cześć Anna").contains("wtorek, 5 stycznia 2027 o 09:00").contains("Chcesz odwołać?")
                .contains("Gdzie: ul. Długa 1, Poznań").contains("300 zł");
        assertThat(mail.html()).contains("Odwołaj moją wizytę").contains("Otwórz mapę");
    }

    @Test
    void aConfirmationInPortugueseUsesPortugueseWordsAndDates() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_REMINDER, snapshot(), BUSINESS, "anna@example.com", null, "pt-PT");

        assertThat(mail.subject()).startsWith("Lembrete: Braids");
        assertThat(mail.text()).contains("Olá Anna").contains("terça-feira, 5 de janeiro de 2027, às 09:00").contains("Precisa de cancelar?");
    }

    @Test
    void anUnknownLanguageFallsBackToEnglish() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(), BUSINESS, "anna@example.com", null, "de");

        assertThat(mail.subject()).startsWith("Your appointment is confirmed");
    }

    @Test
    void pointsTakeThePluralTheLanguageNeeds() {
        MessageTexts pl = MessageTexts.of("pl");
        assertThat(pl.points(1)).isEqualTo("1 punkt");
        assertThat(pl.points(3)).isEqualTo("3 punkty");
        assertThat(pl.points(5)).isEqualTo("5 punktów");
        assertThat(pl.points(12)).isEqualTo("12 punktów");
        assertThat(pl.points(22)).isEqualTo("22 punkty");
        assertThat(new LoyaltyNote(120, "50 zł off", 30L).sentence(MessageTexts.of("pt"))).isEqualTo("Tem 120 pontos: faltam 30 para 50 zł off.");
        assertThat(new LoyaltyNote(1, null, null).sentence()).isEqualTo("You have 1 point. Ask about using them at your next visit.");
    }

    @Test
    void aTextMessageInPolishStaysPlainAscii() {
        SmsMessage sms = SmsComposer.compose(NotificationKind.CLIENT_REMINDER_SMS, snapshot(), BUSINESS, "+48600100200", "pl");

        assertThat(sms.text()).startsWith("Miss Laura: przypomnienie o wizycie Braids, wt. 5 sty o 09:00").matches("[\\x20-\\x7E]*");
    }
}
