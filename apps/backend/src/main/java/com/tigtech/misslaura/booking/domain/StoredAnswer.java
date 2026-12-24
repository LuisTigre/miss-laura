package com.tigtech.misslaura.booking.domain;

import java.util.List;

/**
 * One answer as saved on the appointment. The label and type are copied at booking time, so editing the survey later
 * never changes history. {@code answer} is a string, or a list of strings for a multiple-choice question; {@code order}
 * keeps the order of the survey because the stored JSON does not.
 */
public record StoredAnswer(String label, SurveyQuestionType type, Object answer, int order) {

    /** The answer as one line of text. */
    public String text() {
        if (answer instanceof List<?> list) {
            return String.join(", ", list.stream().map(String::valueOf).toList());
        }
        return String.valueOf(answer);
    }
}
