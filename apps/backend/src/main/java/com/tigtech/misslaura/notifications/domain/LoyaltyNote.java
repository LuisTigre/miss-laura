package com.tigtech.misslaura.notifications.domain;

/**
 * What a client's own confirmation or reminder email says about her points. Built when the email is sent, so the balance
 * is current. {@code nextRewardName} is null when there is no further reward to work towards.
 */
public record LoyaltyNote(long balance, String nextRewardName, Long pointsToNext) {

    /** The sentence: "You have 120 points: 30 more for 50 PLN off." */
    public String sentence() {
        String points = balance == 1 ? "1 point" : balance + " points";
        if (nextRewardName != null && pointsToNext != null) {
            return "You have " + points + ": " + pointsToNext + " more for " + nextRewardName + ".";
        }
        return balance > 0 ? "You have " + points + ". Ask about using them at your next visit." : null;
    }
}
