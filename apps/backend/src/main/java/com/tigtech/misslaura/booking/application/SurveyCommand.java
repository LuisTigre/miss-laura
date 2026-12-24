package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.SurveyDateMode;
import com.tigtech.misslaura.booking.domain.SurveyPosition;
import com.tigtech.misslaura.booking.domain.SurveyQuestionType;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * The editable survey, questions in display order. A question whose id is one of the survey's own is updated; any other
 * id (a temporary one chosen by the page) makes a new question, and conditions may point at it by that temporary id.
 */
public record SurveyCommand(String name, String intro, SurveyPosition position, boolean active, List<QuestionCommand> questions) {

    public record QuestionCommand(UUID id, String label, String helpText, SurveyQuestionType type, List<String> options,
                                  boolean required, boolean active, UUID showIfQuestionId, String showIfAnswer,
                                  BigDecimal numberMin, BigDecimal numberMax, SurveyDateMode dateMode) {
    }
}
