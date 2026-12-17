package com.tigtech.misslaura.booking.domain;

import java.util.List;
import java.util.UUID;

/**
 * One question of a survey. A question with {@code showIfQuestionId} is shown only when that (earlier) question was
 * answered with {@code showIfAnswer}.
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
        String showIfAnswer
) {
}
