package com.tigtech.misslaura.booking.domain;

import com.tigtech.misslaura.shared.domain.ApplicationException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What a survey the owner builds must look like. */
public final class SurveyDefinitionRules {

    public static final int MAX_QUESTIONS = 40;
    public static final int MAX_OPTIONS = 30;

    private SurveyDefinitionRules() {
    }

    /**
     * Checks the questions in display order. A choice question needs options; others must have none. A condition may
     * only point at an earlier question that is not conditional itself (one level only) and, for a choice question,
     * at one of its options.
     */
    public static void validate(String name, List<SurveyQuestionView> questions) {
        if (name == null || name.isBlank()) {
            throw ApplicationException.badRequest("Survey name is required.");
        }
        if (questions.size() > MAX_QUESTIONS) {
            throw ApplicationException.badRequest("A survey can have at most " + MAX_QUESTIONS + " questions.");
        }
        Map<UUID, SurveyQuestionView> earlier = new HashMap<>();
        Set<UUID> seen = new HashSet<>();
        for (SurveyQuestionView question : questions) {
            if (question.label() == null || question.label().isBlank()) {
                throw ApplicationException.badRequest("Every question needs a text.");
            }
            if (question.type() == null) {
                throw ApplicationException.badRequest("Every question needs a type.");
            }
            if (!seen.add(question.id())) {
                throw ApplicationException.badRequest("A question appears twice.");
            }
            if (question.type().hasOptions()) {
                List<String> options = question.options() == null ? List.of() : question.options();
                if (options.size() < 2) {
                    throw ApplicationException.badRequest("\"" + question.label() + "\" needs at least two options.");
                }
                if (options.size() > MAX_OPTIONS || options.stream().anyMatch(o -> o == null || o.isBlank())
                        || options.stream().distinct().count() != options.size()) {
                    throw ApplicationException.badRequest("The options of \"" + question.label() + "\" must be different and not empty.");
                }
            } else if (question.options() != null && !question.options().isEmpty()) {
                throw ApplicationException.badRequest("\"" + question.label() + "\" cannot have options.");
            }
            if (question.type() != SurveyQuestionType.NUMBER && (question.numberMin() != null || question.numberMax() != null)) {
                throw ApplicationException.badRequest("Only a Number question can have a smallest or largest answer.");
            }
            if (question.numberMin() != null && question.numberMax() != null && question.numberMin().compareTo(question.numberMax()) > 0) {
                throw ApplicationException.badRequest("In \"" + question.label() + "\" the smallest answer is bigger than the largest.");
            }
            if (question.type() != SurveyQuestionType.DATE && question.dateMode() != null) {
                throw ApplicationException.badRequest("Only a Date question can ask for a date or a time.");
            }
            if (question.showIfQuestionId() != null) {
                SurveyQuestionView controlling = earlier.get(question.showIfQuestionId());
                if (controlling == null) {
                    throw ApplicationException.badRequest("\"" + question.label() + "\" can only depend on an earlier question.");
                }
                if (controlling.showIfQuestionId() != null) {
                    throw ApplicationException.badRequest("A question cannot depend on a question that is itself conditional.");
                }
                if (question.showIfAnswer() == null || question.showIfAnswer().isBlank()) {
                    throw ApplicationException.badRequest("Say which answer shows \"" + question.label() + "\".");
                }
                if (controlling.type().hasOptions() && !controlling.options().contains(question.showIfAnswer())) {
                    throw ApplicationException.badRequest("The answer that shows \"" + question.label() + "\" must be one of the options.");
                }
            }
            earlier.put(question.id(), question);
        }
    }
}
