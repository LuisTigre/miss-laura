package com.tigtech.misslaura.notifications.domain;

/**
 * What a client's own confirmation or reminder email says about her points. Built when the email is sent, so the balance
 * is current. {@code nextRewardName} is null when there is no further reward to work towards.
 */
public record LoyaltyNote(long balance, String nextRewardName, Long pointsToNext) {

    /** The sentence: "You have 120 points: 30 more for 50 PLN off." */
    public String sentence() {
        return sentence(MessageTexts.of(MessageTexts.DEFAULT));
    }

    /** The same sentence in the language of {@code m}. */
    public String sentence(MessageTexts m) {
        String points = m.points(balance);
        if (nextRewardName != null && pointsToNext != null) {
            return m.t("loyalty.next", "points", points, "more", pointsToNext, "reward", nextRewardName);
        }
        return balance > 0 ? m.t("loyalty.ask", "points", points) : null;
    }
}
