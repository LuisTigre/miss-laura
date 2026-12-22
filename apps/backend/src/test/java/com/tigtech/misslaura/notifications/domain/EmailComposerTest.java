package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EmailComposerTest {

    private static final BusinessInfo BUSINESS = new BusinessInfo("Miss Laura", "+48 600 000 000", "@misslaura",
            ZoneId.of("Europe/Warsaw"), "https://laura.example", "laura@example.com");

    private static AppointmentSnapshot snapshot(String clientName, String notes) {
        return snapshot(clientName, notes, 0, 0);
    }

    private static AppointmentSnapshot snapshot(String clientName, String notes, int deposit, int paid) {
        return new AppointmentSnapshot(UUID.randomUUID(), "Braids", Instant.parse("2027-01-05T08:00:00Z"),
                Instant.parse("2027-01-05T10:00:00Z"), 30000, deposit, paid, "PLN", clientName, "+48 600 100 200", "anna@example.com",
                notes, "token123", false);
    }

    @Test
    void theConfirmationShowsTheTimeInTheBusinessZoneAndALinkToCancel() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Anna Kowalska", null), BUSINESS, "anna@example.com");

        assertThat(mail.to()).isEqualTo("anna@example.com");
        assertThat(mail.subject()).contains("Braids").contains("Tue 5 Jan, 09:00");
        assertThat(mail.text()).contains("Tuesday, 5 January 2027 at 09:00").contains("300 zł")
                .contains("https://laura.example/cancel/token123").contains("Hi Anna");
        assertThat(mail.html()).contains("https://laura.example/cancel/token123");
        assertThat(mail.replyTo()).isEqualTo("laura@example.com");
    }

    @Test
    void theBusinessBrandAndAddressAreUsedWhenSet() {
        BusinessInfo branded = new BusinessInfo("Studio K", null, null, ZoneId.of("Europe/Lisbon"), "https://k.example", null,
                "https://cdn.example/logo.webp", "#1f6feb", "Rua Augusta 1, Lisboa");
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Ana", null), branded, "ana@example.com");

        assertThat(mail.html()).contains("src=\"https://cdn.example/logo.webp\"").contains("#1f6feb").doesNotContain("#a8578f")
                .contains("Rua Augusta 1, Lisboa").contains("https://www.google.com/maps/search/?api=1&amp;query=Rua+Augusta+1%2C+Lisboa");
        assertThat(mail.text()).contains("Where: Rua Augusta 1, Lisboa").contains("08:00");
    }

    @Test
    void aColourTooPaleToReadFallsBackToTheAppsOwn() {
        BusinessInfo pale = new BusinessInfo("Studio K", null, null, ZoneId.of("Europe/Warsaw"), "https://k.example", null,
                null, "#fff8e0", null);
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Ana", null), pale, "ana@example.com");

        assertThat(mail.html()).contains("#a8578f").doesNotContain("#fff8e0").doesNotContain("<img");
        assertThat(EmailComposer.textOn("#ffd54f")).isEqualTo("#14111a");
        assertThat(EmailComposer.textOn("#1f6feb")).isEqualTo("#ffffff");
    }

    @Test
    void theOwnerCopyListsTheClientDetailsAndDoesNotOfferACancelLink() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.OWNER_NEW_BOOKING, snapshot("Anna Kowalska", "Shoulder length"), BUSINESS, "laura@example.com");

        assertThat(mail.subject()).startsWith("New booking: Anna Kowalska");
        assertThat(mail.text()).contains("+48 600 100 200").contains("anna@example.com").contains("Shoulder length");
        assertThat(mail.text()).doesNotContain("/cancel/");
        assertThat(mail.replyTo()).isNull();
    }

    @Test
    void textFromTheClientIsEscapedInTheHtml() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.OWNER_NEW_BOOKING, snapshot("<b>Eve</b>", "<script>alert(1)</script>"), BUSINESS, "laura@example.com");

        assertThat(mail.html()).doesNotContain("<script>").doesNotContain("<b>Eve</b>");
        assertThat(mail.html()).contains("&lt;script&gt;");
    }

    @Test
    void theCancellationInvitesTheClientToBookAgain() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CANCELLED, snapshot("Anna Kowalska", null), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("https://laura.example/book").doesNotContain("Need to cancel?");
    }

    @Test
    void everyEmailKindHasATemplate() {
        for (NotificationKind kind : NotificationKind.values()) {
            if (kind.channel() != Channel.EMAIL) {
                continue;
            }
            EmailMessage mail = EmailComposer.compose(kind, snapshot("Anna Kowalska", null), BUSINESS, "x@example.com");
            assertThat(mail.subject()).isNotBlank();
            assertThat(mail.html()).contains("Miss Laura");
        }
    }

    @Test
    void aPaidDepositIsShownWithWhatIsLeftToPay() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Anna Kowalska", null, 10000, 10000), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("Deposit paid: 100 zł").contains("To pay at the visit: 200 zł");
    }

    @Test
    void anUnpaidDepositIsAskedForDirectly() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Anna Kowalska", null, 10000, 0), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("Deposit due: 100 zł");
    }

    @Test
    void theOwnerIsToldToRefundAPaidDepositWhenTheClientCancels() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.OWNER_CANCELLED, snapshot("Anna Kowalska", null, 10000, 10000), BUSINESS, "laura@example.com");

        assertThat(mail.text()).contains("A deposit of 100 zł was paid online").contains("Refund it");
    }

    @Test
    void theReminderMentionsTheVisitAndWhoToContact() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_REMINDER, snapshot("Anna Kowalska", null), BUSINESS, "anna@example.com");

        assertThat(mail.subject()).startsWith("Reminder:");
        assertThat(mail.text()).contains("Call +48 600 000 000").contains("@misslaura");
    }

    @Test
    void theReviewRequestLinksToTheReviewPage() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_REVIEW_REQUEST, snapshot("Anna Kowalska", null), BUSINESS, "anna@example.com");

        assertThat(mail.subject()).isEqualTo("How was your visit to Miss Laura?");
        assertThat(mail.text()).contains("Hi Anna").contains("Leave a review: https://laura.example/review/token123").doesNotContain("Need to cancel?");
        assertThat(mail.html()).contains("href=\"https://laura.example/review/token123\"").contains(">Leave a review<");
    }
}
