package com.tigtech.misslaura.notifications.domain;

import com.tigtech.misslaura.shared.events.AppointmentSnapshot;
import com.tigtech.misslaura.shared.events.BookingContent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BookingContentEmailTest {

    private static final BusinessInfo BUSINESS = new BusinessInfo("Miss Laura", "+48 600 000 000", "@misslaura",
            ZoneId.of("Europe/Warsaw"), "https://laura.example", "laura@example.com");
    private static final String LINK = "Afro Braids with Miss Laura";

    private static AppointmentSnapshot snapshot(String serviceName, int price, int deposit, int paid, BookingContent content) {
        return new AppointmentSnapshot(UUID.randomUUID(), serviceName, Instant.parse("2027-01-04T09:00:00Z"),
                Instant.parse("2027-01-04T15:00:00Z"), price, deposit, paid, "PLN", "Anna Kowalska", "+48 600 100 200",
                "anna@example.com", null, "token123", false, content);
    }

    private static BookingContent content(boolean showPrices, Integer agreed, String mode, String instructions, String answers,
                                          String confirmation, String welcome, boolean first) {
        return new BookingContent(LINK, showPrices, agreed, mode, instructions, answers, confirmation, welcome, first, false);
    }

    private static final BookingContent PLAIN = content(true, null, null, null, null, null, null, false);

    @Test
    void aTimeOnlyBookingNamesTheLinkAndNeverPrintsNull() {
        AppointmentSnapshot noService = snapshot(null, 0, 0, 0, PLAIN);

        for (NotificationKind kind : NotificationKind.values()) {
            if (kind.channel() != Channel.EMAIL) {
                continue;
            }
            EmailMessage mail = EmailComposer.compose(kind, noService, BUSINESS, "x@example.com");
            assertThat(mail.subject()).doesNotContain("null");
            assertThat(mail.text()).doesNotContain("null");
            assertThat(mail.html()).doesNotContain("null");
        }
        EmailMessage confirmation = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, noService, BUSINESS, "anna@example.com");
        assertThat(confirmation.subject()).isEqualTo("Your appointment is confirmed: " + LINK + ", Mon 4 Jan, 10:00");
        assertThat(confirmation.text()).contains("Booking: " + LINK);
        assertThat(EmailComposer.compose(NotificationKind.CLIENT_REMINDER, noService, BUSINESS, "a@b.c").subject())
                .isEqualTo("Reminder: " + LINK + " on Mon 4 Jan, 10:00");
        assertThat(EmailComposer.compose(NotificationKind.OWNER_NEW_BOOKING, noService, BUSINESS, "laura@example.com").subject())
                .contains(LINK).doesNotContain("null");
    }

    @Test
    void theWordNullFromAnOldBookingIsNeverShownEither() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("null", 0, 0, 0, PLAIN), BUSINESS, "a@b.c");

        assertThat(mail.subject()).contains(LINK).doesNotContain("null");
    }

    @Test
    void theTextMessageAndTheCalendarEventUseTheLinkNameToo() {
        AppointmentSnapshot noService = snapshot(null, 0, 0, 0, PLAIN);

        assertThat(SmsComposer.compose(NotificationKind.CLIENT_REMINDER_SMS, noService, BUSINESS, "+48600100200").text())
                .contains("Afro Braids with Miss Laura").doesNotContain("null");
        assertThat(CalendarEventComposer.compose(noService, BUSINESS).summary()).isEqualTo(LINK + " · Anna Kowalska");
        assertThat(CalendarEventComposer.compose(noService, BUSINESS).description()).doesNotContain("null").doesNotContain("Price:");
    }

    @Test
    void aServiceBookingStillSaysService() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Knotless braids", 45000, 0, 0, PLAIN), BUSINESS, "a@b.c");

        assertThat(mail.text()).contains("Service: Knotless braids").contains("Price: 450 zł");
    }

    @Test
    void theConfirmationSaysHelloAndAFirstBookingGetsTheDefaultWelcome() {
        BookingContent first = content(true, null, null, null, null, null, null, true);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(null, 0, 0, 0, first), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("Hi Anna").contains("Welcome, Anna! This is your first booking with Miss Laura");
        assertThat(mail.html()).contains("Welcome, Anna!");
    }

    @Test
    void aReturningClientGetsNoWelcome() {
        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(null, 0, 0, 0, PLAIN), BUSINESS, "anna@example.com");

        assertThat(mail.text()).doesNotContain("Welcome");
    }

    @Test
    void theEditableWelcomeAndConfirmationTextsAreUsedWithTheirPlaceholdersFilled() {
        BookingContent custom = content(true, null, null, null, null,
                "Thank you {firstName}! We are set for {date} at {time}.", "Welcome to {linkName}, {firstName}.", true);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(null, 0, 0, 0, custom), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("Thank you Anna! We are set for Monday, 4 January 2027 at 10:00.")
                .contains("Welcome to Afro Braids with Miss Laura, Anna.").doesNotContain("This is your first booking");
    }

    @Test
    void theWelcomeAppearsOnlyInTheConfirmation() {
        BookingContent first = content(true, null, null, null, null, null, null, true);

        EmailMessage reminder = EmailComposer.compose(NotificationKind.CLIENT_REMINDER, snapshot(null, 0, 0, 0, first), BUSINESS, "anna@example.com");

        assertThat(reminder.text()).doesNotContain("Welcome");
    }

    @Test
    void theCancelLinkIsAClearButtonInTheConfirmationAndTheReminder() {
        for (NotificationKind kind : new NotificationKind[]{NotificationKind.CLIENT_CONFIRMATION, NotificationKind.CLIENT_REMINDER}) {
            EmailMessage mail = EmailComposer.compose(kind, snapshot(null, 0, 0, 0, PLAIN), BUSINESS, "anna@example.com");

            assertThat(mail.html()).contains(">Cancel my appointment</a>").contains("href=\"https://laura.example/cancel/token123\"");
            assertThat(mail.text()).contains("Need to cancel? https://laura.example/cancel/token123");
        }
    }

    @Test
    void hiddenPricesAreNeverShownToTheClientButTheAgreedPriceIs() {
        BookingContent hidden = content(false, 35000, "MANUAL", null, null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Braids", 45000, 10000, 0, hidden), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("Agreed price: 350 zł").doesNotContain("450").doesNotContain("Deposit").doesNotContain("Price:");
    }

    @Test
    void hiddenPricesWithoutAnAgreedPriceShowNoPriceAtAll() {
        BookingContent hidden = content(false, null, null, null, null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Braids", 45000, 10000, 0, hidden), BUSINESS, "anna@example.com");

        assertThat(mail.text()).doesNotContain("zł").doesNotContain("Deposit").doesNotContain("Price");
        assertThat(mail.html()).doesNotContain("zł");
    }

    @Test
    void theOwnerStillSeesThePriceAndTheAgreedPrice() {
        BookingContent hidden = content(false, 35000, "MANUAL", null, null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.OWNER_NEW_BOOKING, snapshot("Braids", 45000, 0, 0, hidden), BUSINESS, "laura@example.com");

        assertThat(mail.text()).contains("Agreed price: 350 zł").contains("Payment: Cash or bank transfer");
    }

    @Test
    void theAgreedPriceReplacesThePriceAndIsTheTotalForWhatIsLeftToPay() {
        BookingContent agreed = content(true, 35000, null, null, null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot("Braids", 45000, 10000, 10000, agreed), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("Agreed price: 350 zł").contains("To pay at the visit: 250 zł").doesNotContain("450");
    }

    @Test
    void manualPaymentInstructionsAreShownInTheConfirmationAndEscapedInTheHtml() {
        BookingContent manual = content(true, null, "MANUAL", "Pay by transfer to PL00 1234.\nUse <your name> as the title.", null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(null, 0, 0, 0, manual), BUSINESS, "anna@example.com");

        assertThat(mail.text()).contains("How to pay:").contains("PL00 1234");
        assertThat(mail.html()).contains("How to pay").contains("Use &lt;your name&gt; as the title.").contains("<br>").doesNotContain("<your name>");
    }

    @Test
    void onlinePaymentShowsNoManualInstructions() {
        BookingContent online = content(true, null, "ONLINE", "Pay by transfer", null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(null, 0, 0, 0, online), BUSINESS, "anna@example.com");

        assertThat(mail.text()).doesNotContain("How to pay").doesNotContain("Pay by transfer");
    }

    @Test
    void aSettledManualPaymentNoLongerAsksForPayment() {
        BookingContent manual = content(true, 35000, "MANUAL", "Pay by transfer", null, null, null, false);

        EmailMessage mail = EmailComposer.compose(NotificationKind.CLIENT_REMINDER, snapshot(null, 0, 0, 35000, manual), BUSINESS, "anna@example.com");

        assertThat(mail.text()).doesNotContain("How to pay");
    }

    @Test
    void theSurveyAnswersAreSummarisedForTheClientAndTheOwner() {
        BookingContent answered = content(true, null, null, null, "Is this your first time?: Yes\nHair length: Long <b>", null, null, false);

        EmailMessage client = EmailComposer.compose(NotificationKind.CLIENT_CONFIRMATION, snapshot(null, 0, 0, 0, answered), BUSINESS, "anna@example.com");
        EmailMessage owner = EmailComposer.compose(NotificationKind.OWNER_NEW_BOOKING, snapshot(null, 0, 0, 0, answered), BUSINESS, "laura@example.com");

        assertThat(client.text()).contains("Your answers:").contains("- Is this your first time?: Yes").contains("- Hair length: Long <b>");
        assertThat(client.html()).contains("<li>Is this your first time?: Yes</li>").contains("Long &lt;b&gt;");
        assertThat(owner.text()).contains("Survey answers:").contains("- Is this your first time?: Yes");
    }
}
