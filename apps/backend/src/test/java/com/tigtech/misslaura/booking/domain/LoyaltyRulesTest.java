package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LoyaltyRulesTest {

    private static final UUID CLIENT = UUID.randomUUID();
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T10:00:00Z");

    private static LoyaltySettings perVisit(int points) {
        return new LoyaltySettings(true, EarnMode.PER_VISIT, BigDecimal.valueOf(points), null, 0, null);
    }

    private static LoyaltySettings perAmount(String pointsPerPln) {
        return new LoyaltySettings(true, EarnMode.PER_AMOUNT, new BigDecimal(pointsPerPln), null, 0, null);
    }

    private static LoyaltyGroupTerms terms(boolean optedOut, String multiplier) {
        return new LoyaltyGroupTerms(UUID.randomUUID(), optedOut, new BigDecimal(multiplier), null, null);
    }

    private static LoyaltyEntry entry(long id, int points, LoyaltyReason reason, Instant at) {
        return new LoyaltyEntry(id, CLIENT, points, reason, null, null, null, at, "test", null);
    }

    private static LoyaltyEntry reversal(long id, int points, long reverses, Instant at) {
        return new LoyaltyEntry(id, CLIENT, points, LoyaltyReason.REVERSED, null, null, null, at, "test", reverses);
    }

    // ---- earning

    @Test
    void perVisitEarnsTheSameForEveryAppointment() {
        assertThat(LoyaltyRules.pointsToEarn(perVisit(10), LoyaltyGroupTerms.NONE, 0)).isEqualTo(10);
        assertThat(LoyaltyRules.pointsToEarn(perVisit(10), LoyaltyGroupTerms.NONE, 90_000)).isEqualTo(10);
    }

    @Test
    void perAmountEarnsPerWholeCurrencyUnitOfTheTotal() {
        assertThat(LoyaltyRules.pointsToEarn(perAmount("1"), LoyaltyGroupTerms.NONE, 45_000)).isEqualTo(450);
        assertThat(LoyaltyRules.pointsToEarn(perAmount("0.5"), LoyaltyGroupTerms.NONE, 45_000)).isEqualTo(225);
        assertThat(LoyaltyRules.pointsToEarn(perAmount("1"), LoyaltyGroupTerms.NONE, 0)).isZero();
    }

    @Test
    void aGroupMultiplierScalesTheResultAndHalvesRoundUp() {
        assertThat(LoyaltyRules.pointsToEarn(perVisit(10), terms(false, "1.5"), 0)).isEqualTo(15);
        assertThat(LoyaltyRules.pointsToEarn(perVisit(5), terms(false, "1.5"), 0)).isEqualTo(8);
        assertThat(LoyaltyRules.pointsToEarn(perAmount("1"), terms(false, "2"), 10_000)).isEqualTo(200);
    }

    @Test
    void aGroupCanOptOut() {
        assertThat(LoyaltyRules.pointsToEarn(perVisit(10), terms(true, "1"), 10_000)).isZero();
    }

    @Test
    void aGroupCanUseItsOwnModeAndRate() {
        var own = new LoyaltyGroupTerms(UUID.randomUUID(), false, BigDecimal.ONE, EarnMode.PER_AMOUNT, new BigDecimal("2"));
        assertThat(LoyaltyRules.pointsToEarn(perVisit(10), own, 10_000)).isEqualTo(200);
        var rateOnly = new LoyaltyGroupTerms(UUID.randomUUID(), false, BigDecimal.ONE, null, new BigDecimal("30"));
        assertThat(LoyaltyRules.pointsToEarn(perVisit(10), rateOnly, 10_000)).isEqualTo(30);
    }

    @Test
    void nothingIsEarnedWhileTheProgramIsOff() {
        assertThat(LoyaltyRules.pointsToEarn(LoyaltySettings.OFF, LoyaltyGroupTerms.NONE, 10_000)).isZero();
        var off = new LoyaltySettings(false, EarnMode.PER_VISIT, BigDecimal.TEN, null, 5, 5);
        assertThat(LoyaltyRules.pointsToEarn(off, LoyaltyGroupTerms.NONE, 10_000)).isZero();
    }

    // ---- ledger

    @Test
    void theBalanceIsTheSumOfTheLedger() {
        var ledger = List.of(entry(1, 100, LoyaltyReason.EARNED, T0), entry(2, -40, LoyaltyReason.REDEEMED, T0),
                entry(3, 15, LoyaltyReason.MANUAL_ADJUSTMENT, T0), reversal(4, -100, 1, T0));
        assertThat(LoyaltyRules.balance(ledger)).isEqualTo(-25);
        assertThat(LoyaltyRules.balance(List.of())).isZero();
    }

    @Test
    void aVisitsEarnedLinesCanBeFoundUntilTheyAreReversed() {
        var earned = new LoyaltyEntry(1, CLIENT, 10, LoyaltyReason.EARNED, APPOINTMENT, null, null, T0, "system", null);
        var welcome = new LoyaltyEntry(2, CLIENT, 50, LoyaltyReason.WELCOME, APPOINTMENT, null, null, T0, "system", null);
        var other = new LoyaltyEntry(3, CLIENT, 10, LoyaltyReason.EARNED, UUID.randomUUID(), null, null, T0, "system", null);
        List<LoyaltyEntry> ledger = new ArrayList<>(List.of(earned, welcome, other));
        assertThat(LoyaltyRules.earnedBy(ledger, APPOINTMENT)).containsExactly(earned, welcome);
        ledger.add(reversal(4, -10, 1, T0));
        assertThat(LoyaltyRules.earnedBy(ledger, APPOINTMENT)).containsExactly(welcome);
        assertThat(LoyaltyRules.hasWelcome(ledger)).isTrue();
        ledger.add(reversal(5, -50, 2, T0));
        assertThat(LoyaltyRules.earnedBy(ledger, APPOINTMENT)).isEmpty();
        assertThat(LoyaltyRules.hasWelcome(ledger)).isFalse();
    }

    @Test
    void aRedemptionIsActiveUntilItIsUndone() {
        var redeemed = new LoyaltyEntry(7, CLIENT, -100, LoyaltyReason.REDEEMED, APPOINTMENT, UUID.randomUUID(), null, T0, "owner", null);
        List<LoyaltyEntry> ledger = new ArrayList<>(List.of(redeemed));
        assertThat(LoyaltyRules.activeRedemption(ledger, APPOINTMENT)).contains(redeemed);
        ledger.add(reversal(8, 100, 7, T0));
        assertThat(LoyaltyRules.activeRedemption(ledger, APPOINTMENT)).isEmpty();
    }

    // ---- expiry

    @Test
    void oldPointsExpireAndRecentOnesStay() {
        Instant cutoff = Instant.parse("2026-06-01T00:00:00Z");
        var ledger = List.of(entry(1, 50, LoyaltyReason.EARNED, Instant.parse("2025-12-01T00:00:00Z")),
                entry(2, 30, LoyaltyReason.EARNED, Instant.parse("2026-07-01T00:00:00Z")));
        assertThat(LoyaltyRules.expiredPoints(ledger, cutoff)).isEqualTo(50);
    }

    @Test
    void spendingUsesTheOldestPointsFirstSoTheyDoNotExpireTwice() {
        Instant cutoff = Instant.parse("2026-06-01T00:00:00Z");
        var ledger = List.of(entry(1, 50, LoyaltyReason.EARNED, Instant.parse("2025-12-01T00:00:00Z")),
                entry(2, 30, LoyaltyReason.EARNED, Instant.parse("2026-07-01T00:00:00Z")),
                entry(3, -40, LoyaltyReason.REDEEMED, Instant.parse("2026-02-01T00:00:00Z")));
        assertThat(LoyaltyRules.expiredPoints(ledger, cutoff)).isEqualTo(10);
    }

    @Test
    void expiringTakesNothingWhenEverythingWasSpent() {
        Instant cutoff = Instant.parse("2026-06-01T00:00:00Z");
        var ledger = List.of(entry(1, 50, LoyaltyReason.EARNED, Instant.parse("2025-12-01T00:00:00Z")),
                entry(2, -50, LoyaltyReason.REDEEMED, Instant.parse("2026-02-01T00:00:00Z")));
        assertThat(LoyaltyRules.expiredPoints(ledger, cutoff)).isZero();
    }

    @Test
    void anExpiryLineIsNotExpiredAgain() {
        Instant cutoff = Instant.parse("2026-06-01T00:00:00Z");
        var ledger = List.of(entry(1, 50, LoyaltyReason.EARNED, Instant.parse("2025-12-01T00:00:00Z")),
                entry(2, -50, LoyaltyReason.EXPIRED, Instant.parse("2026-06-02T00:00:00Z")));
        assertThat(LoyaltyRules.expiredPoints(ledger, cutoff)).isZero();
    }

    @Test
    void aReversalTakesBackTheCreditItUndoesNotTheOldestOne() {
        Instant cutoff = Instant.parse("2026-06-01T00:00:00Z");
        var ledger = List.of(entry(1, 50, LoyaltyReason.EARNED, Instant.parse("2025-12-01T00:00:00Z")),
                entry(2, 30, LoyaltyReason.EARNED, Instant.parse("2026-07-01T00:00:00Z")),
                reversal(3, -30, 2, Instant.parse("2026-07-02T00:00:00Z")));
        assertThat(LoyaltyRules.expiredPoints(ledger, cutoff)).isEqualTo(50);
    }

    @Test
    void aRefundedRewardStartsAFreshLife() {
        Instant cutoff = Instant.parse("2026-06-01T00:00:00Z");
        var ledger = List.of(entry(1, 50, LoyaltyReason.EARNED, Instant.parse("2025-12-01T00:00:00Z")),
                entry(2, -50, LoyaltyReason.REDEEMED, Instant.parse("2026-02-01T00:00:00Z")),
                reversal(3, 50, 2, Instant.parse("2026-07-01T00:00:00Z")));
        assertThat(LoyaltyRules.expiredPoints(ledger, cutoff)).isZero();
    }

    // ---- rewards

    private static LoyaltyRewardView reward(String name, int cost, RewardType type, Integer value, boolean active) {
        return new LoyaltyRewardView(UUID.randomUUID(), name, cost, type, null, value, active, 0);
    }

    @Test
    void theNextRewardIsTheCheapestOneStillOutOfReach() {
        var fifty = reward("50 PLN off", 150, RewardType.DISCOUNT_AMOUNT, 5000, true);
        var ten = reward("10 percent", 100, RewardType.DISCOUNT_PERCENT, 10, true);
        var hidden = reward("Old", 120, RewardType.DISCOUNT_AMOUNT, 1000, false);
        assertThat(LoyaltyRules.nextReward(120, List.of(fifty, ten, hidden))).contains(fifty);
        assertThat(LoyaltyRules.nextReward(20, List.of(fifty, ten, hidden))).contains(ten);
        assertThat(LoyaltyRules.nextReward(150, List.of(fifty, ten, hidden))).isEmpty();
        assertThat(LoyaltyRules.nextReward(0, List.of())).isEmpty();
    }

    @Test
    void onlyActiveRewardsWithinTheBalanceAreAffordable() {
        var fifty = reward("50 PLN off", 150, RewardType.DISCOUNT_AMOUNT, 5000, true);
        var ten = reward("10 percent", 100, RewardType.DISCOUNT_PERCENT, 10, true);
        var hidden = reward("Old", 50, RewardType.DISCOUNT_AMOUNT, 1000, false);
        assertThat(LoyaltyRules.affordable(120, List.of(fifty, ten, hidden))).containsExactly(ten);
        assertThat(LoyaltyRules.affordable(150, List.of(fifty, ten, hidden))).containsExactly(ten, fifty);
    }

    @Test
    void discountsNeverExceedTheTotal() {
        var amount = reward("50 PLN off", 100, RewardType.DISCOUNT_AMOUNT, 5000, true);
        assertThat(LoyaltyRules.discountFor(amount, 45_000, 0)).isEqualTo(5000);
        assertThat(LoyaltyRules.discountFor(amount, 3000, 0)).isEqualTo(3000);
        var percent = reward("15 percent", 100, RewardType.DISCOUNT_PERCENT, 15, true);
        assertThat(LoyaltyRules.discountFor(percent, 45_000, 0)).isEqualTo(6750);
        assertThat(LoyaltyRules.discountFor(percent, 0, 0)).isZero();
        var free = new LoyaltyRewardView(UUID.randomUUID(), "Free takedown", 200, RewardType.FREE_SERVICE, UUID.randomUUID(), null, true, 0);
        assertThat(LoyaltyRules.discountFor(free, 45_000, 8000)).isEqualTo(8000);
        assertThat(LoyaltyRules.discountFor(free, 5000, 8000)).isEqualTo(5000);
    }

    // ---- birthday

    @Test
    void aBirthdayIsDueOnTheDayAndForAFewDaysAfter() {
        assertThat(LoyaltyRules.birthdayDue(3, 14, LocalDate.of(2027, 3, 14))).contains(LocalDate.of(2027, 3, 14));
        assertThat(LoyaltyRules.birthdayDue(3, 14, LocalDate.of(2027, 3, 17))).contains(LocalDate.of(2027, 3, 14));
        assertThat(LoyaltyRules.birthdayDue(3, 14, LocalDate.of(2027, 3, 18))).isEmpty();
        assertThat(LoyaltyRules.birthdayDue(3, 14, LocalDate.of(2027, 3, 13))).isEmpty();
        assertThat(LoyaltyRules.birthdayDue(null, null, LocalDate.of(2027, 3, 14))).isEmpty();
    }

    @Test
    void aBirthdayJustBeforeNewYearIsStillDueInJanuary() {
        assertThat(LoyaltyRules.birthdayDue(12, 31, LocalDate.of(2027, 1, 2))).contains(LocalDate.of(2026, 12, 31));
    }

    @Test
    void the29thOfFebruaryFallsOnThe28thInAYearWithoutOne() {
        assertThat(LoyaltyRules.birthdayDue(2, 29, LocalDate.of(2027, 2, 28))).contains(LocalDate.of(2027, 2, 28));
        assertThat(LoyaltyRules.birthdayDue(2, 29, LocalDate.of(2028, 2, 29))).contains(LocalDate.of(2028, 2, 29));
        assertThat(LoyaltyRules.isValidDayMonth(2, 29)).isTrue();
        assertThat(LoyaltyRules.isValidDayMonth(2, 30)).isFalse();
        assertThat(LoyaltyRules.isValidDayMonth(4, 31)).isFalse();
        assertThat(LoyaltyRules.isValidDayMonth(13, 1)).isFalse();
    }

    @Test
    void aBirthdayIsGivenOncePerYear() {
        LocalDate occurrence = LocalDate.of(2027, 3, 14);
        var given = new LoyaltyEntry(1, CLIENT, 20, LoyaltyReason.BIRTHDAY, null, null, LoyaltyRules.birthdayNote(occurrence), T0, "system", null);
        assertThat(LoyaltyRules.birthdayGiven(List.of(given), occurrence)).isTrue();
        assertThat(LoyaltyRules.birthdayGiven(List.of(given), LocalDate.of(2028, 3, 14))).isFalse();
        assertThat(LoyaltyRules.birthdayGiven(List.of(given, reversal(2, -20, 1, T0)), occurrence)).isFalse();
    }
}
