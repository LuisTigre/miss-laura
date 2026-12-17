package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A reusable set of questions the client answers while booking. Questions are in display order. */
public record SurveyView(
        UUID id,
        String name,
        String intro,
        SurveyPosition position,
        boolean active,
        Instant createdAt,
        List<SurveyQuestionView> questions
) {

    public List<SurveyQuestionView> activeQuestions() {
        return questions.stream().filter(SurveyQuestionView::active).toList();
    }
}
