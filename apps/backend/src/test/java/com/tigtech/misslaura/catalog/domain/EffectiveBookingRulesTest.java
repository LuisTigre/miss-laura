package com.tigtech.misslaura.catalog.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EffectiveBookingRulesTest {

    private static final UUID SERVICE = UUID.randomUUID();

    private static final RuleSet BUSINESS = new RuleSet(true, 720, 60, 24, 0, ServiceSelection.TIME_ONLY, null, 360,
            false, null, null, java.util.Set.of(PaymentMode.ONLINE), null, null, null, null);

    private static RuleSet level(Boolean showPrices, Integer minNotice, Integer maxAdvance, Integer cancellation,
                                 Integer buffer, ServiceSelection selection, UUID service, Integer timeOnly) {
        return new RuleSet(showPrices, minNotice, maxAdvance, cancellation, buffer, selection, service, timeOnly);
    }

    @Test
    void withNothingOverriddenTheBusinessDefaultsApply() {
        var rules = EffectiveBookingRules.resolve(BUSINESS, null, null, null);

        assertThat(rules.showPrices()).isTrue();
        assertThat(rules.minNoticeMinutes()).isEqualTo(720);
        assertThat(rules.maxAdvanceDays()).isEqualTo(60);
        assertThat(rules.cancellationNoticeHours()).isEqualTo(24);
        assertThat(rules.serviceSelection()).isEqualTo(ServiceSelection.TIME_ONLY);
        assertThat(rules.timeOnlyDurationMinutes()).isEqualTo(360);
        assertThat(rules.defaultServiceId()).isNull();
    }

    @Test
    void aNullFieldFallsThroughToTheLevelAbove() {
        var group = level(null, 60, null, null, null, null, null, null);
        var link = level(null, null, 10, null, null, null, null, null);

        var rules = EffectiveBookingRules.resolve(BUSINESS, group, link, null);

        assertThat(rules.minNoticeMinutes()).isEqualTo(60);
        assertThat(rules.maxAdvanceDays()).isEqualTo(10);
        assertThat(rules.cancellationNoticeHours()).isEqualTo(24);
    }

    @Test
    void anExplicitFalseOrZeroDoesNotFallThrough() {
        var group = level(false, 0, null, 0, null, null, null, null);

        var rules = EffectiveBookingRules.resolve(BUSINESS, group, null, null);

        assertThat(rules.showPrices()).isFalse();
        assertThat(rules.minNoticeMinutes()).isZero();
        assertThat(rules.cancellationNoticeHours()).isZero();
    }

    @Test
    void theMostSpecificLevelWins() {
        var group = level(false, 120, 30, 48, 15, ServiceSelection.PRESET, SERVICE, null);
        var link = level(true, null, null, 12, null, ServiceSelection.CLIENT_CHOOSES, null, null);
        var client = level(null, null, null, 72, null, null, null, null);

        var rules = EffectiveBookingRules.resolve(BUSINESS, group, link, client);

        assertThat(rules.showPrices()).isTrue();
        assertThat(rules.minNoticeMinutes()).isEqualTo(120);
        assertThat(rules.cancellationNoticeHours()).isEqualTo(72);
        assertThat(rules.bufferMinutes()).isEqualTo(15);
        assertThat(rules.serviceSelection()).isEqualTo(ServiceSelection.CLIENT_CHOOSES);
        assertThat(rules.defaultServiceId()).isEqualTo(SERVICE);
    }

    @Test
    void aLinkCanOverrideAGroupSetToTimeOnlyBackToClientChooses() {
        var group = level(null, null, null, null, null, ServiceSelection.TIME_ONLY, null, 300);
        var link = level(null, null, null, null, null, ServiceSelection.CLIENT_CHOOSES, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, null).serviceSelection()).isEqualTo(ServiceSelection.TIME_ONLY);
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, null).timeOnlyDurationMinutes()).isEqualTo(300);
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, link, null).serviceSelection()).isEqualTo(ServiceSelection.CLIENT_CHOOSES);
    }

    @Test
    void anAnonymousVisitorGetsTheGroupRulesAndAMatchedClientGetsHerOwn() {
        var group = level(null, null, null, 24, null, null, null, null);
        var client = level(null, null, null, 72, null, null, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, null).cancellationNoticeHours()).isEqualTo(24);
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, client).cancellationNoticeHours()).isEqualTo(72);
    }

    @Test
    void withoutMinNoticeKeepsEverythingElse() {
        var rules = EffectiveBookingRules.resolve(BUSINESS, null, null, null).withoutMinNotice();

        assertThat(rules.minNoticeMinutes()).isZero();
        assertThat(rules.maxAdvanceDays()).isEqualTo(60);
    }

    @Test
    void incompleteBusinessDefaultsAreRejected() {
        assertThatThrownBy(() -> EffectiveBookingRules.resolve(RuleSet.EMPTY, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
