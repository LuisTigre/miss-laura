package com.tigtech.misslaura.booking.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The points program as pure rules: how many points a visit earns, what a ledger adds up to, which points expire, which
 * reward comes next and what a reward takes off. No storage, no clock: everything is passed in.
 */
public final class LoyaltyRules {

    /** A birthday is still awarded this many days late, so a day the daily job missed is not lost. */
    public static final int BIRTHDAY_CATCH_UP_DAYS = 3;

    private LoyaltyRules() {
    }

    /**
     * Points for one completed appointment. Zero when the program is off or the client's group opted out. The group may
     * change the mode and rate and then multiplies the result; halves round up.
     */
    public static int pointsToEarn(LoyaltySettings settings, LoyaltyGroupTerms terms, int totalCents) {
        if (!settings.enabled() || terms.optedOut()) {
            return 0;
        }
        EarnMode mode = terms.earnMode() != null ? terms.earnMode() : settings.earnMode();
        BigDecimal rate = terms.earnRate() != null ? terms.earnRate() : settings.earnRate();
        BigDecimal base = mode == EarnMode.PER_VISIT
                ? rate
                : rate.multiply(BigDecimal.valueOf(Math.max(0, totalCents))).movePointLeft(2);
        int points = base.multiply(terms.multiplier()).setScale(0, RoundingMode.HALF_UP).intValue();
        return Math.max(0, points);
    }

    public static long balance(List<LoyaltyEntry> entries) {
        return entries.stream().mapToLong(LoyaltyEntry::points).sum();
    }

    /** Ids of the lines that another line has reversed. */
    public static Set<Long> reversedIds(List<LoyaltyEntry> entries) {
        Set<Long> reversed = new HashSet<>();
        for (LoyaltyEntry e : entries) {
            if (e.reversesId() != null) {
                reversed.add(e.reversesId());
            }
        }
        return reversed;
    }

    /** The points an appointment earned (earned and welcome lines) that nobody has reversed yet. */
    public static List<LoyaltyEntry> earnedBy(List<LoyaltyEntry> entries, UUID appointmentId) {
        Set<Long> reversed = reversedIds(entries);
        return entries.stream()
                .filter(e -> appointmentId.equals(e.appointmentId()) && !reversed.contains(e.id()) && e.points() > 0
                        && (e.reason() == LoyaltyReason.EARNED || e.reason() == LoyaltyReason.WELCOME))
                .toList();
    }

    /** The reward line of an appointment that was not undone, if any. */
    public static Optional<LoyaltyEntry> activeRedemption(List<LoyaltyEntry> entries, UUID appointmentId) {
        Set<Long> reversed = reversedIds(entries);
        return entries.stream()
                .filter(e -> e.reason() == LoyaltyReason.REDEEMED && appointmentId.equals(e.appointmentId()) && !reversed.contains(e.id()))
                .findFirst();
    }

    /** True when the client has a welcome line that was not reversed. */
    public static boolean hasWelcome(List<LoyaltyEntry> entries) {
        Set<Long> reversed = reversedIds(entries);
        return entries.stream().anyMatch(e -> e.reason() == LoyaltyReason.WELCOME && !reversed.contains(e.id()));
    }

    /**
     * Points that have outlived their time. Credits are used oldest first: a reward, an adjustment or an expiry takes from
     * the oldest points that are left, while a reversal takes back exactly the credit it undoes. What remains of credits
     * created before {@code cutoff} is what expires now.
     */
    public static int expiredPoints(List<LoyaltyEntry> entries, Instant cutoff) {
        Map<Long, int[]> lots = new LinkedHashMap<>();
        Map<Long, Instant> created = new LinkedHashMap<>();
        for (LoyaltyEntry e : entries.stream().sorted(Comparator.comparingLong(LoyaltyEntry::id)).toList()) {
            if (e.points() > 0) {
                lots.put(e.id(), new int[] {e.points()});
                created.put(e.id(), e.createdAt());
                continue;
            }
            int need = -e.points();
            int[] target = e.reversesId() == null ? null : lots.get(e.reversesId());
            if (target != null) {
                int taken = Math.min(need, target[0]);
                target[0] -= taken;
                need -= taken;
            }
            for (int[] lot : lots.values()) {
                if (need == 0) {
                    break;
                }
                int taken = Math.min(need, lot[0]);
                lot[0] -= taken;
                need -= taken;
            }
        }
        int expired = 0;
        for (Map.Entry<Long, int[]> lot : lots.entrySet()) {
            if (created.get(lot.getKey()).isBefore(cutoff)) {
                expired += lot.getValue()[0];
            }
        }
        return expired;
    }

    /** The cheapest active reward the client cannot afford yet; empty when she can afford them all (or there are none). */
    public static Optional<LoyaltyRewardView> nextReward(long balance, List<LoyaltyRewardView> rewards) {
        return rewards.stream().filter(r -> r.active() && r.pointsCost() > balance).min(Comparator.comparingInt(LoyaltyRewardView::pointsCost));
    }

    public static List<LoyaltyRewardView> affordable(long balance, List<LoyaltyRewardView> rewards) {
        return rewards.stream().filter(r -> r.active() && r.pointsCost() <= balance)
                .sorted(Comparator.comparingInt(LoyaltyRewardView::pointsCost)).toList();
    }

    /**
     * What a reward takes off an appointment whose total is {@code baseCents}. A free service takes off the price of that
     * service on the appointment ({@code serviceCents}, zero when it is not there). Never more than the total.
     */
    public static int discountFor(LoyaltyRewardView reward, int baseCents, int serviceCents) {
        int base = Math.max(0, baseCents);
        int discount = switch (reward.type()) {
            case DISCOUNT_AMOUNT -> reward.value() == null ? 0 : reward.value();
            case DISCOUNT_PERCENT -> reward.value() == null ? 0
                    : BigDecimal.valueOf(base).multiply(BigDecimal.valueOf(reward.value())).movePointLeft(2)
                    .setScale(0, RoundingMode.HALF_UP).intValue();
            case FREE_SERVICE -> serviceCents;
        };
        return Math.max(0, Math.min(discount, base));
    }

    /** The date of a birthday in a year: 29 February falls on 28 February in a year that has no 29th. */
    public static LocalDate birthdayIn(int year, int month, int day) {
        if (month == 2 && day == 29 && !Year.isLeap(year)) {
            return LocalDate.of(year, Month.FEBRUARY, 28);
        }
        return LocalDate.of(year, month, day);
    }

    /** Whether a day and month are a real calendar date (29 February allowed). */
    public static boolean isValidDayMonth(int month, int day) {
        return month >= 1 && month <= 12 && day >= 1 && day <= java.time.YearMonth.of(2024, month).lengthOfMonth();
    }

    /**
     * The birthday occurrence that is due today: this year's, or last year's just after New Year, when it fell today or in
     * the last {@link #BIRTHDAY_CATCH_UP_DAYS} days. Empty when there is none.
     */
    public static Optional<LocalDate> birthdayDue(Integer month, Integer day, LocalDate today) {
        if (month == null || day == null || !isValidDayMonth(month, day)) {
            return Optional.empty();
        }
        List<LocalDate> candidates = new ArrayList<>();
        candidates.add(birthdayIn(today.getYear(), month, day));
        candidates.add(birthdayIn(today.getYear() - 1, month, day));
        return candidates.stream()
                .filter(d -> !d.isAfter(today) && !d.plusDays(BIRTHDAY_CATCH_UP_DAYS).isBefore(today))
                .max(Comparator.naturalOrder());
    }

    /** The note of a birthday line, which also tells the daily job that this year's birthday was already given. */
    public static String birthdayNote(LocalDate occurrence) {
        return "Birthday " + occurrence.getYear();
    }

    public static boolean birthdayGiven(List<LoyaltyEntry> entries, LocalDate occurrence) {
        Set<Long> reversed = reversedIds(entries);
        String note = birthdayNote(occurrence);
        return entries.stream().anyMatch(e -> e.reason() == LoyaltyReason.BIRTHDAY && note.equals(e.note()) && !reversed.contains(e.id()));
    }
}
