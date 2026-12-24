package com.tigtech.misslaura.booking.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * One question of a survey. A question with {@code showIfQuestionId} is shown only when that (earlier) question was
 * answered with {@code showIfAnswer}. A Number question may have a range ({@code numberMin}, {@code numberMax}, each
 * optional); a Date question has a {@code dateMode} (date, time, or both). Both are null on every other type.
 */
public record SurveyQuestionView(
        UUID id,
        String label,
        String helpText,
        SurveyQuestionType type,
        List<String> options,
        boolean required,
        int sortOrder,
        boolean active,
        UUID showIfQuestionId,
        String showIfAnswer,
        BigDecimal numberMin,
        BigDecimal numberMax,
        SurveyDateMode dateMode
) {

    /** What a Date question asks for; a question saved before the setting existed asks for a date. */
    public SurveyDateMode effectiveDateMode() {
        return dateMode == null ? SurveyDateMode.DATE : dateMode;
    }
}
