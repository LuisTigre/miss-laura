package com.tigtech.misslaura.shared.events;

/**
 * What the booking flow decided about an appointment's content: where it was booked, whether prices may be shown,
 * the agreed price, how it is paid, the answers the client gave and the texts of the confirmation. The texts are
 * already resolved (business, group, link) but still contain their placeholders.
 *
 * @param linkName                 the booking link's public title; stands in for a missing service name
 * @param showPrices               false when the client's group hides prices: no catalog price or deposit in her messages
 * @param agreedPriceCents         the price the client and Miss Laura agreed beforehand, or null
 * @param paymentMode              {@code ONLINE}, {@code MANUAL} or null
 * @param manualPaymentInstructions how to pay by cash or transfer; null when there are none
 * @param answersSummary           survey answers, one "Label: answer" line each, or null
 * @param confirmationMessage      replaces the default opening of the confirmation email; null for the default
 * @param welcomeMessage           the paragraph added to the first booking's confirmation; null for the default
 * @param firstBooking             true when the client had no other booking before this one
 * @param loyaltyEligible          true when this booking proved who the client is, so a message to her may show her loyalty points;
 *                                 the balance itself is looked up when the message is sent
 * @param language                 the client's language ("en", "pt" or "pl") for messages to her; null when not known
 */
public record BookingContent(
        String linkName,
        boolean showPrices,
        Integer agreedPriceCents,
        String paymentMode,
        String manualPaymentInstructions,
        String answersSummary,
        String confirmationMessage,
        String welcomeMessage,
        boolean firstBooking,
        boolean loyaltyEligible,
        String language
) {

    public static final BookingContent NONE = new BookingContent(null, true, null, null, null, null, null, null, false, false, null);

    /** Content whose client language is not known. */
    public BookingContent(String linkName, boolean showPrices, Integer agreedPriceCents, String paymentMode, String manualPaymentInstructions,
                          String answersSummary, String confirmationMessage, String welcomeMessage, boolean firstBooking, boolean loyaltyEligible) {
        this(linkName, showPrices, agreedPriceCents, paymentMode, manualPaymentInstructions, answersSummary, confirmationMessage,
                welcomeMessage, firstBooking, loyaltyEligible, null);
    }
}
