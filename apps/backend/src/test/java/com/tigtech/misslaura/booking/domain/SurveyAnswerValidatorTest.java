package com.tigtech.misslaura.booking.domain;

import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SurveyAnswerValidatorTest {

    private static final UUID FIRST_TIME = UUID.randomUUID();
    private static final UUID LAST_VISIT = UUID.randomUUID();
    private static final UUID LENGTH = UUID.randomUUID();
    private static final UUID EXTRAS = UUID.randomUUID();
    private static final UUID AGE = UUID.randomUUID();
    private static final UUID ALLERGY = UUID.randomUUID();
    private static final UUID BIRTHDAY = UUID.randomUUID();

    private static SurveyQuestionView question(UUID id, String label, SurveyQuestionType type, List<String> options, boolean required,
                                               int order, UUID showIf, String showIfAnswer, boolean active) {
        return new SurveyQuestionView(id, label, null, type, options, required, order, active, showIf, showIfAnswer, null, null, null);
    }

    private static SurveyView single(SurveyQuestionView question) {
        return new SurveyView(UUID.randomUUID(), "One question", null, SurveyPosition.AFTER_TIME, true,
                Instant.parse("2027-01-01T00:00:00Z"), List.of(question));
    }

    @Test
    void aNumberMustBeInsideItsRangeWhenOneIsSet() {
        UUID id = UUID.randomUUID();
        SurveyView survey = single(new SurveyQuestionView(id, "How many people?", null, SurveyQuestionType.NUMBER, List.of(), true, 0,
                true, null, null, new java.math.BigDecimal("1"), new java.math.BigDecimal("4.00"), null));

        assertThat(SurveyAnswerValidator.validate(survey, answers(id, "4")).get(id).answer()).isEqualTo("4");
        assertThat(SurveyAnswerValidator.validate(survey, answers(id, 1)).get(id).answer()).isEqualTo("1");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(survey, answers(id, "0")))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("at least 1");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(survey, answers(id, "5")))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("at most 4");
    }

    @Test
    void aDateQuestionAsksForADateATimeOrBoth() {
        UUID date = UUID.randomUUID();
        UUID time = UUID.randomUUID();
        UUID both = UUID.randomUUID();
        SurveyView survey = new SurveyView(UUID.randomUUID(), "Dates", null, SurveyPosition.AFTER_TIME, true,
                Instant.parse("2027-01-01T00:00:00Z"), List.of(
                new SurveyQuestionView(date, "Last visit", null, SurveyQuestionType.DATE, List.of(), false, 0, true, null, null, null, null, null),
                new SurveyQuestionView(time, "Arrival time", null, SurveyQuestionType.DATE, List.of(), false, 1, true, null, null, null, null,
                        SurveyDateMode.TIME),
                new SurveyQuestionView(both, "Event", null, SurveyQuestionType.DATE, List.of(), false, 2, true, null, null, null, null,
                        SurveyDateMode.DATE_TIME)));

        var stored = SurveyAnswerValidator.validate(survey, answers(date, "2027-02-03", time, "09:30", both, "2027-02-03T14:05"));

        assertThat(stored.get(date).answer()).isEqualTo("2027-02-03");
        assertThat(stored.get(time).answer()).isEqualTo("09:30");
        assertThat(stored.get(both).answer()).isEqualTo("2027-02-03 14:05");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(survey, answers(time, "2027-02-03")))
                .isInstanceOf(ApplicationException.class);
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(survey, answers(both, "2027-02-03")))
                .isInstanceOf(ApplicationException.class);
    }

    private static final SurveyView SURVEY = new SurveyView(UUID.randomUUID(), "New client intake", "Tell us a bit", SurveyPosition.AFTER_TIME, true,
            Instant.parse("2027-01-01T00:00:00Z"), List.of(
            question(FIRST_TIME, "Is this your first time?", SurveyQuestionType.YES_NO, List.of(), true, 0, null, null, true),
            question(LAST_VISIT, "When was your last braids appointment?", SurveyQuestionType.DATE, List.of(), true, 1, FIRST_TIME, "No", true),
            question(LENGTH, "Hair length", SurveyQuestionType.SINGLE_CHOICE, List.of("Short", "Shoulder", "Long"), true, 2, null, null, true),
            question(EXTRAS, "Extras", SurveyQuestionType.MULTIPLE_CHOICE, List.of("Curls", "Beads", "Takedown"), false, 3, null, null, true),
            question(AGE, "Child's age", SurveyQuestionType.NUMBER, List.of(), false, 4, null, null, true),
            question(ALLERGY, "Allergies", SurveyQuestionType.LONG_TEXT, List.of(), false, 5, null, null, true),
            question(BIRTHDAY, "Retired question", SurveyQuestionType.SHORT_TEXT, List.of(), true, 6, null, null, false)));

    private static Map<String, Object> answers(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i].toString(), pairs[i + 1]);
        }
        return map;
    }

    @Test
    void storesTheLabelAndTypeCopiedFromTheQuestionAndKeepsTheSurveyOrder() {
        var stored = SurveyAnswerValidator.validate(SURVEY, answers(
                LENGTH.toString(), "Long", FIRST_TIME.toString(), true, EXTRAS.toString(), List.of("Beads", "Curls")));

        assertThat(stored).containsOnlyKeys(FIRST_TIME, LENGTH, EXTRAS);
        assertThat(stored.get(FIRST_TIME).label()).isEqualTo("Is this your first time?");
        assertThat(stored.get(FIRST_TIME).type()).isEqualTo(SurveyQuestionType.YES_NO);
        assertThat(stored.get(FIRST_TIME).answer()).isEqualTo("Yes");
        assertThat(stored.get(EXTRAS).answer()).isEqualTo(List.of("Beads", "Curls"));
        assertThat(SurveyAnswerValidator.summaryLines(stored))
                .containsExactly("Is this your first time?: Yes", "Hair length: Long", "Extras: Beads, Curls");
    }

    @Test
    void aMissingRequiredAnswerIsRefusedWithTheQuestion() {
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), "Yes")))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("Hair length");
    }

    @Test
    void aBlankRequiredAnswerCountsAsMissing() {
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "   ")))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("Hair length");
    }

    @Test
    void aChoiceThatIsNotAmongTheOptionsIsRefused() {
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY,
                answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Bald")))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("Hair length");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY,
                answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Long", EXTRAS.toString(), List.of("Beads", "Glitter"))))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("Extras");
    }

    @Test
    void aConditionalQuestionMustBeAnsweredOnlyWhenItIsShown() {
        var firstTime = SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Short"));
        assertThat(firstTime).doesNotContainKey(LAST_VISIT);

        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), "No", LENGTH.toString(), "Short")))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("last braids appointment");

        var returning = SurveyAnswerValidator.validate(SURVEY,
                answers(FIRST_TIME.toString(), "No", LAST_VISIT.toString(), "2026-10-01", LENGTH.toString(), "Short"));
        assertThat(returning.get(LAST_VISIT).answer()).isEqualTo("2026-10-01");
    }

    @Test
    void anAnswerToAHiddenQuestionIsDroppedNotStored() {
        var stored = SurveyAnswerValidator.validate(SURVEY, answers(
                FIRST_TIME.toString(), "Yes", LAST_VISIT.toString(), "2026-10-01", LENGTH.toString(), "Short"));

        assertThat(stored).containsOnlyKeys(FIRST_TIME, LENGTH);
    }

    @Test
    void inactiveAndUnknownQuestionsAreIgnoredAndNeverRequired() {
        var stored = SurveyAnswerValidator.validate(SURVEY, answers(
                FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Short", BIRTHDAY.toString(), "May", UUID.randomUUID().toString(), "x"));

        assertThat(stored).containsOnlyKeys(FIRST_TIME, LENGTH);
    }

    @Test
    void numbersAndDatesAreChecked() {
        Map<String, Object> base = answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Short");
        base.put(AGE.toString(), "twelve");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, base)).isInstanceOf(ApplicationException.class).hasMessageContaining("Child's age");

        Map<String, Object> ok = answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Short");
        ok.put(AGE.toString(), "7,50");
        assertThat(SurveyAnswerValidator.validate(SURVEY, ok).get(AGE).answer()).isEqualTo("7.5");

        var dated = answers(FIRST_TIME.toString(), "No", LAST_VISIT.toString(), "31/12/2026", LENGTH.toString(), "Short");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, dated)).isInstanceOf(ApplicationException.class);
    }

    @Test
    void yesNoAcceptsBooleansAndRefusesAnythingElse() {
        assertThat(SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), true, LENGTH.toString(), "Short")).get(FIRST_TIME).answer())
                .isEqualTo("Yes");
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), "maybe", LENGTH.toString(), "Short")))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void tooLongTextIsRefused() {
        assertThatThrownBy(() -> SurveyAnswerValidator.validate(SURVEY, answers(
                FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Short", ALLERGY.toString(), "x".repeat(2001))))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("too long");
    }

    @Test
    void editingTheSurveyDoesNotChangeAnswersAlreadyStored() {
        var stored = SurveyAnswerValidator.validate(SURVEY, answers(FIRST_TIME.toString(), "Yes", LENGTH.toString(), "Short"));

        var edited = new SurveyView(SURVEY.id(), "Renamed", null, SurveyPosition.BEFORE_TIME, true, SURVEY.createdAt(), List.of(
                question(LENGTH, "How long is your hair?", SurveyQuestionType.SHORT_TEXT, List.of(), true, 0, null, null, true)));
        SurveyAnswerValidator.validate(edited, answers(LENGTH.toString(), "Medium"));

        assertThat(stored.get(LENGTH).label()).isEqualTo("Hair length");
        assertThat(stored.get(LENGTH).type()).isEqualTo(SurveyQuestionType.SINGLE_CHOICE);
        assertThat(stored.get(LENGTH).answer()).isEqualTo("Short");
    }

    @Test
    void noSurveyMeansNoAnswersAreStored() {
        assertThat(SurveyAnswerValidator.validate(null, answers(LENGTH.toString(), "Short"))).isEmpty();
    }
}
