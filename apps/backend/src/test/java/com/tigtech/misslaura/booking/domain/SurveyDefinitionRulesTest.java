package com.tigtech.misslaura.booking.domain;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SurveyDefinitionRulesTest {

    private static SurveyQuestionView q(UUID id, String label, SurveyQuestionType type, List<String> options, UUID showIf, String answer) {
        return new SurveyQuestionView(id, label, null, type, options, false, 0, true, showIf, answer, null, null, null);
    }

    @Test
    void aRangeAndADateModeBelongToTheirOwnTypes() {
        java.math.BigDecimal one = java.math.BigDecimal.ONE;
        java.math.BigDecimal ten = java.math.BigDecimal.TEN;
        assertThatCode(() -> SurveyDefinitionRules.validate("Intake", List.of(
                new SurveyQuestionView(A, "People", null, SurveyQuestionType.NUMBER, List.of(), false, 0, true, null, null, one, ten, null),
                new SurveyQuestionView(B, "When", null, SurveyQuestionType.DATE, List.of(), false, 1, true, null, null, null, null,
                        SurveyDateMode.DATE_TIME)))).doesNotThrowAnyException();
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("Intake", List.of(
                new SurveyQuestionView(A, "People", null, SurveyQuestionType.NUMBER, List.of(), false, 0, true, null, null, ten, one, null))))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("smallest answer is bigger");
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("Intake", List.of(
                new SurveyQuestionView(A, "Name", null, SurveyQuestionType.SHORT_TEXT, List.of(), false, 0, true, null, null, one, null, null))))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("Intake", List.of(
                new SurveyQuestionView(A, "Name", null, SurveyQuestionType.SHORT_TEXT, List.of(), false, 0, true, null, null, null, null,
                        SurveyDateMode.TIME))))
                .isInstanceOf(ApplicationException.class);
    }

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final UUID C = UUID.randomUUID();

    @Test
    void aSimpleSurveyIsValid() {
        assertThatCode(() -> SurveyDefinitionRules.validate("Intake", List.of(
                q(A, "First time?", SurveyQuestionType.YES_NO, List.of(), null, null),
                q(B, "Last visit?", SurveyQuestionType.DATE, List.of(), A, "No")))).doesNotThrowAnyException();
    }

    @Test
    void aChoiceQuestionNeedsAtLeastTwoDifferentOptions() {
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("S", List.of(q(A, "Length", SurveyQuestionType.SINGLE_CHOICE, List.of("Short"), null, null))))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("S", List.of(q(A, "Length", SurveyQuestionType.SINGLE_CHOICE, List.of("Short", "Short"), null, null))))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void aTextQuestionCannotHaveOptions() {
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("S", List.of(q(A, "Notes", SurveyQuestionType.SHORT_TEXT, List.of("x"), null, null))))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void aConditionCanOnlyPointAtAnEarlierQuestion() {
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("S", List.of(
                q(B, "Last visit?", SurveyQuestionType.DATE, List.of(), A, "No"),
                q(A, "First time?", SurveyQuestionType.YES_NO, List.of(), null, null))))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("earlier");
    }

    @Test
    void conditionsAreOneLevelOnly() {
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("S", List.of(
                q(A, "First time?", SurveyQuestionType.YES_NO, List.of(), null, null),
                q(B, "Last visit?", SurveyQuestionType.DATE, List.of(), A, "No"),
                q(C, "Which salon?", SurveyQuestionType.SHORT_TEXT, List.of(), B, "x"))))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("itself conditional");
    }

    @Test
    void aConditionOnAChoiceMustNameOneOfItsOptions() {
        assertThatThrownBy(() -> SurveyDefinitionRules.validate("S", List.of(
                q(A, "Length", SurveyQuestionType.SINGLE_CHOICE, List.of("Short", "Long"), null, null),
                q(B, "Why short?", SurveyQuestionType.SHORT_TEXT, List.of(), A, "Medium"))))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void aSurveyNeedsAName() {
        assertThatThrownBy(() -> SurveyDefinitionRules.validate(" ", List.of())).isInstanceOf(ApplicationException.class);
    }
}
