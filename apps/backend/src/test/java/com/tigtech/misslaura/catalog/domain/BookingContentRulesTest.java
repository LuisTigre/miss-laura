package com.tigtech.misslaura.catalog.domain;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingContentRulesTest {

    private static final UUID INTAKE = UUID.randomUUID();
    private static final UUID GROUP_SURVEY = UUID.randomUUID();
    private static final UUID LINK_SURVEY = UUID.randomUUID();

    private static final RuleSet BUSINESS = new RuleSet(true, 720, 60, 24, 0, ServiceSelection.TIME_ONLY, null, 360,
            false, INTAKE, null, Set.of(PaymentMode.ONLINE), "Business transfer details", "Business confirmation", null, null);

    private static RuleSet content(Boolean askAgreedPrice, UUID survey, Boolean noSurvey, Set<PaymentMode> modes, String instructions,
                                   String confirmation, String welcome, Integer deposit) {
        return new RuleSet(null, null, null, null, null, null, null, null, askAgreedPrice, survey, noSurvey, modes, instructions,
                confirmation, welcome, deposit);
    }

    @Test
    void theBusinessDefaultsApplyWhenNothingIsOverridden() {
        var rules = EffectiveBookingRules.resolve(BUSINESS, null, null, null);

        assertThat(rules.askAgreedPrice()).isFalse();
        assertThat(rules.surveyId()).isEqualTo(INTAKE);
        assertThat(rules.paymentModes()).containsExactly(PaymentMode.ONLINE);
        assertThat(rules.manualPaymentInstructions()).isEqualTo("Business transfer details");
        assertThat(rules.confirmationMessage()).isEqualTo("Business confirmation");
        assertThat(rules.welcomeMessage()).isNull();
        assertThat(rules.clientDepositCents()).isNull();
    }

    @Test
    void aGroupAsksForAnAgreedPriceAndALinkCanTurnItBackOff() {
        var group = content(true, null, null, null, null, null, null, null);
        var link = content(false, null, null, null, null, null, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, null).askAgreedPrice()).isTrue();
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, link, null).askAgreedPrice()).isFalse();
    }

    @Test
    void theSurveyIsResolvedBusinessThenGroupThenLink() {
        var group = content(null, GROUP_SURVEY, null, null, null, null, null, null);
        var link = content(null, LINK_SURVEY, null, null, null, null, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, null, null, null).surveyId()).isEqualTo(INTAKE);
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, null).surveyId()).isEqualTo(GROUP_SURVEY);
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, link, null).surveyId()).isEqualTo(LINK_SURVEY);
    }

    @Test
    void aGroupCanSayNoSurveyAndALinkCanPickOneAgain() {
        var noSurvey = content(null, null, true, null, null, null, null, null);
        var link = content(null, LINK_SURVEY, null, null, null, null, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, noSurvey, null, null).surveyId()).isNull();
        assertThat(EffectiveBookingRules.resolve(BUSINESS, noSurvey, link, null).surveyId()).isEqualTo(LINK_SURVEY);
    }

    @Test
    void aLinkCanTurnTheSurveyOffForItself() {
        var group = content(null, GROUP_SURVEY, null, null, null, null, null, null);
        var link = content(null, null, true, null, null, null, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, link, null).surveyId()).isNull();
    }

    @Test
    void paymentModesInheritAndOverrideAsAWhole() {
        var group = content(null, null, null, Set.of(PaymentMode.MANUAL), null, null, null, null);
        var link = content(null, null, null, Set.of(PaymentMode.ONLINE, PaymentMode.MANUAL), null, null, null, null);

        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, null, null).paymentModes()).containsExactly(PaymentMode.MANUAL);
        assertThat(EffectiveBookingRules.resolve(BUSINESS, group, link, null).paymentModes())
                .containsExactlyInAnyOrder(PaymentMode.ONLINE, PaymentMode.MANUAL);
    }

    @Test
    void theTextsInheritFromTheLevelAbove() {
        var group = content(null, null, null, null, "Pay Laura in cash", null, "Welcome, {firstName}!", null);
        var link = content(null, null, null, null, null, "Thanks {firstName}, see you on {date} at {time}.", null, null);

        var rules = EffectiveBookingRules.resolve(BUSINESS, group, link, null);

        assertThat(rules.manualPaymentInstructions()).isEqualTo("Pay Laura in cash");
        assertThat(rules.welcomeMessage()).isEqualTo("Welcome, {firstName}!");
        assertThat(rules.confirmationMessage()).startsWith("Thanks");
    }

    @Test
    void aClientsOwnDepositAndPaymentModesWin() {
        var group = content(null, null, null, Set.of(PaymentMode.ONLINE), null, null, null, null);
        var client = content(null, null, null, Set.of(PaymentMode.MANUAL), null, null, null, 0);

        var rules = EffectiveBookingRules.resolve(BUSINESS, group, null, client);

        assertThat(rules.paymentModes()).containsExactly(PaymentMode.MANUAL);
        assertThat(rules.clientDepositCents()).isZero();
    }

    @Test
    void aMatchedClientOnAGroupLinkBringsHerTermsButNeverWidensAvailability() {
        var group = new RuleSet(null, 720, 30, null, 15, null, null, null, null, null, null, null, null, null, null, null);
        var client = new RuleSet(false, 0, 365, 72, 0, null, null, null, null, null, null, Set.of(PaymentMode.MANUAL), null, null, null, 0);
        var anonymous = EffectiveBookingRules.resolve(BUSINESS, group, null, null);
        var known = EffectiveBookingRules.resolve(BUSINESS, group, null, client);

        var onGroupLink = anonymous.withClientTerms(known);

        assertThat(onGroupLink.minNoticeMinutes()).isEqualTo(720);
        assertThat(onGroupLink.maxAdvanceDays()).isEqualTo(30);
        assertThat(onGroupLink.bufferMinutes()).isEqualTo(15);
        assertThat(onGroupLink.cancellationNoticeHours()).isEqualTo(72);
        assertThat(onGroupLink.showPrices()).isFalse();
        assertThat(onGroupLink.paymentModes()).containsExactly(PaymentMode.MANUAL);
        assertThat(onGroupLink.clientDepositCents()).isZero();
    }

    @Test
    void businessDefaultsThatLeaveOutTheNewRulesAreRejected() {
        var old = new RuleSet(true, 720, 60, 24, 0, ServiceSelection.TIME_ONLY, null, 360);

        assertThatThrownBy(() -> EffectiveBookingRules.resolve(old, null, null, null)).isInstanceOf(IllegalArgumentException.class);
    }
}
