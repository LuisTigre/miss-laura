package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SegmentMatcherTest {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final LocalDate TODAY = LocalDate.of(2027, 6, 15);
    private static final UUID KNOTLESS = UUID.randomUUID();
    private static final UUID TAKEDOWN = UUID.randomUUID();
    private static final UUID GROUP_A = UUID.randomUUID();
    private static final UUID GROUP_B = UUID.randomUUID();

    private static ClientSnapshot client(UUID group, boolean consent, int visits, String lastVisit, UUID... services) {
        return new ClientSnapshot(UUID.randomUUID(), group, consent, visits, lastVisit == null ? null : Instant.parse(lastVisit), Set.of(services));
    }

    private static SegmentFilter services(ServiceMatch match, UUID... ids) {
        return new SegmentFilter(Set.of(ids), match, null, null, null, null, null, null, null);
    }

    private static boolean matches(SegmentFilter filter, ClientSnapshot client) {
        return SegmentMatcher.matches(filter, client, TODAY, WARSAW);
    }

    @Test
    void anEmptyFilterMatchesEveryone() {
        assertThat(matches(SegmentFilter.NONE, client(null, false, 0, null))).isTrue();
    }

    @Test
    void anyOfTheServicesIsEnough() {
        var onlyKnotless = client(GROUP_A, true, 2, "2027-02-01T10:00:00Z", KNOTLESS);

        assertThat(matches(services(ServiceMatch.ANY, KNOTLESS, TAKEDOWN), onlyKnotless)).isTrue();
        assertThat(matches(services(ServiceMatch.ANY, TAKEDOWN), onlyKnotless)).isFalse();
    }

    @Test
    void allOfTheServicesAreNeededWhenAskedFor() {
        var onlyKnotless = client(GROUP_A, true, 2, "2027-02-01T10:00:00Z", KNOTLESS);
        var both = client(GROUP_A, true, 2, "2027-02-01T10:00:00Z", KNOTLESS, TAKEDOWN);

        assertThat(matches(services(ServiceMatch.ALL, KNOTLESS, TAKEDOWN), onlyKnotless)).isFalse();
        assertThat(matches(services(ServiceMatch.ALL, KNOTLESS, TAKEDOWN), both)).isTrue();
    }

    @Test
    void theGroupMustBeTheOneAsked() {
        var filter = new SegmentFilter(null, null, GROUP_A, null, null, null, null, null, null);

        assertThat(matches(filter, client(GROUP_A, false, 0, null))).isTrue();
        assertThat(matches(filter, client(GROUP_B, false, 0, null))).isFalse();
        assertThat(matches(filter, client(null, false, 0, null))).isFalse();
    }

    @Test
    void lastVisitBeforeAndAfterCompareWarsawDates() {
        var lateEvening = client(null, false, 1, "2027-03-01T23:30:00Z");
        var before = new SegmentFilter(null, null, null, LocalDate.of(2027, 3, 2), null, null, null, null, null);
        var after = new SegmentFilter(null, null, null, null, LocalDate.of(2027, 3, 1), null, null, null, null);

        assertThat(matches(before, lateEvening)).isFalse();
        assertThat(matches(after, lateEvening)).isTrue();
    }

    @Test
    void aClientWhoNeverVisitedHasNoLastVisitAndIsLeftOutOfADateFilter() {
        var filter = new SegmentFilter(null, null, null, LocalDate.of(2030, 1, 1), null, null, null, null, null);

        assertThat(matches(filter, client(null, false, 0, null))).isFalse();
    }

    @Test
    void notSeenForMonthsIsRelativeToToday() {
        var filter = new SegmentFilter(null, null, null, null, null, 3, null, null, null);

        assertThat(matches(filter, client(null, false, 1, "2027-03-14T10:00:00Z"))).isTrue();
        assertThat(matches(filter, client(null, false, 1, "2027-03-15T10:00:00Z"))).isFalse();
        assertThat(matches(filter, client(null, false, 1, "2027-06-01T10:00:00Z"))).isFalse();
    }

    @Test
    void visitCountHasAMinimumAndAMaximum() {
        var atLeastThree = new SegmentFilter(null, null, null, null, null, null, 3, null, null);
        var atMostOne = new SegmentFilter(null, null, null, null, null, null, null, 1, null);

        assertThat(matches(atLeastThree, client(null, false, 3, null))).isTrue();
        assertThat(matches(atLeastThree, client(null, false, 2, null))).isFalse();
        assertThat(matches(atMostOne, client(null, false, 1, null))).isTrue();
        assertThat(matches(atMostOne, client(null, false, 2, null))).isFalse();
    }

    @Test
    void consentCanBeRequiredOrExcluded() {
        var agreed = client(null, true, 0, null);
        var notAgreed = client(null, false, 0, null);
        var onlyConsenting = new SegmentFilter(null, null, null, null, null, null, null, null, true);
        var onlyWithout = new SegmentFilter(null, null, null, null, null, null, null, null, false);

        assertThat(matches(onlyConsenting, agreed)).isTrue();
        assertThat(matches(onlyConsenting, notAgreed)).isFalse();
        assertThat(matches(onlyWithout, notAgreed)).isTrue();
        assertThat(matches(onlyWithout, agreed)).isFalse();
    }

    @Test
    void aCampaignFilterLeavesOutClientsWithoutConsentWhateverElseItSays() {
        var saved = new SegmentFilter(Set.of(KNOTLESS), ServiceMatch.ANY, null, null, null, 3, null, null, false);
        var campaign = saved.withConsent();

        assertThat(campaign.marketingConsent()).isTrue();
        assertThat(campaign.notSeenForMonths()).isEqualTo(3);
        assertThat(matches(campaign, client(null, false, 1, "2027-01-01T10:00:00Z", KNOTLESS))).isFalse();
        assertThat(matches(campaign, client(null, true, 1, "2027-01-01T10:00:00Z", KNOTLESS))).isTrue();
    }

    @Test
    void everyConditionMustHoldAtOnce() {
        var filter = new SegmentFilter(Set.of(KNOTLESS), ServiceMatch.ANY, GROUP_A, null, null, 3, 2, null, true);

        assertThat(matches(filter, client(GROUP_A, true, 2, "2027-01-01T10:00:00Z", KNOTLESS))).isTrue();
        assertThat(matches(filter, client(GROUP_B, true, 2, "2027-01-01T10:00:00Z", KNOTLESS))).isFalse();
        assertThat(matches(filter, client(GROUP_A, true, 1, "2027-01-01T10:00:00Z", KNOTLESS))).isFalse();
        assertThat(matches(filter, client(GROUP_A, true, 2, "2027-01-01T10:00:00Z", TAKEDOWN))).isFalse();
    }

    @Test
    void pointsBalanceCanBeFilteredFromAndTo() {
        var rich = new ClientSnapshot(UUID.randomUUID(), null, true, 1, null, Set.of(), 120);
        var poor = new ClientSnapshot(UUID.randomUUID(), null, true, 1, null, Set.of(), 20);
        var atLeast100 = new SegmentFilter(null, null, null, null, null, null, null, null, null, 100, null);
        var atMost50 = new SegmentFilter(null, null, null, null, null, null, null, null, null, null, 50);
        var between = new SegmentFilter(null, null, null, null, null, null, null, null, null, 20, 120);
        assertThat(matches(atLeast100, rich)).isTrue();
        assertThat(matches(atLeast100, poor)).isFalse();
        assertThat(matches(atMost50, poor)).isTrue();
        assertThat(matches(atMost50, rich)).isFalse();
        assertThat(matches(between, rich)).isTrue();
        assertThat(matches(between, poor)).isTrue();
    }
}
