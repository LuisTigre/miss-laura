package com.tigtech.misslaura.booking.domain;

import com.tigtech.misslaura.shared.domain.ApplicationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Checks what a client sent against the survey and produces what is stored on the appointment. Pure Java: the server
 * is the only judge, the page only helps. Answers to inactive or unknown questions, and to questions whose condition
 * is not met, are dropped; a required question that is shown must be answered.
 */
public final class SurveyAnswerValidator {

    static final int SHORT_TEXT_MAX = 300;
    static final int LONG_TEXT_MAX = 2000;

    private SurveyAnswerValidator() {
    }

    /**
     * @param survey the survey in force (may be null: then nothing is stored)
     * @param raw    question id to the raw JSON value: a string, number, boolean or list of strings
     * @return the validated answers in the order of the survey, keyed by question id
     */
    public static Map<UUID, StoredAnswer> validate(SurveyView survey, Map<String, Object> raw) {
        Map<UUID, StoredAnswer> result = new LinkedHashMap<>();
        if (survey == null) {
            return result;
        }
        Map<String, Object> sent = raw == null ? Map.of() : raw;
        Map<UUID, String> answerText = new HashMap<>();
        Map<UUID, List<String>> answerValues = new HashMap<>();
        int order = 0;
        for (SurveyQuestionView question : survey.activeQuestions()) {
            if (!isShown(question, answerValues)) {
                continue;
            }
            Object value = sent.get(question.id().toString());
            List<String> values = normalize(question, value);
            if (values.isEmpty()) {
                if (question.required()) {
                    throw ApplicationException.badRequest("Please answer: " + question.label());
                }
                continue;
            }
            answerValues.put(question.id(), values);
            answerText.put(question.id(), String.join(", ", values));
            Object stored = question.type() == SurveyQuestionType.MULTIPLE_CHOICE ? List.copyOf(values) : values.get(0);
            result.put(question.id(), new StoredAnswer(question.label(), question.type(), stored, order++));
        }
        return result;
    }

    /** A question is shown when it has no condition, or when the question it depends on was shown and answered that way. */
    static boolean isShown(SurveyQuestionView question, Map<UUID, List<String>> answers) {
        if (question.showIfQuestionId() == null) {
            return true;
        }
        List<String> given = answers.get(question.showIfQuestionId());
        if (given == null || question.showIfAnswer() == null) {
            return false;
        }
        String expected = question.showIfAnswer().trim().toLowerCase(Locale.ROOT);
        return given.stream().anyMatch(a -> a.trim().toLowerCase(Locale.ROOT).equals(expected));
    }

    private static List<String> normalize(SurveyQuestionView question, Object value) {
        if (value == null) {
            return List.of();
        }
        return switch (question.type()) {
            case SHORT_TEXT -> text(question, value, SHORT_TEXT_MAX);
            case LONG_TEXT -> text(question, value, LONG_TEXT_MAX);
            case SINGLE_CHOICE -> {
                List<String> one = text(question, value, SHORT_TEXT_MAX);
                one.forEach(v -> mustBeAnOption(question, v));
                yield one;
            }
            case MULTIPLE_CHOICE -> multiple(question, value);
            case YES_NO -> yesNo(question, value);
            case NUMBER -> number(question, value);
            case DATE -> date(question, value);
        };
    }

    private static List<String> text(SurveyQuestionView question, Object value, int max) {
        if (!(value instanceof String s)) {
            throw invalid(question);
        }
        String trimmed = s.trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        if (trimmed.length() > max) {
            throw ApplicationException.badRequest("The answer to \"" + question.label() + "\" is too long (" + max + " characters at most).");
        }
        return List.of(trimmed);
    }

    private static List<String> multiple(SurveyQuestionView question, Object value) {
        if (!(value instanceof List<?> list)) {
            throw invalid(question);
        }
        List<String> picked = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String s)) {
                throw invalid(question);
            }
            String trimmed = s.trim();
            if (trimmed.isEmpty() || picked.contains(trimmed)) {
                continue;
            }
            mustBeAnOption(question, trimmed);
            picked.add(trimmed);
        }
        return picked;
    }

    private static List<String> yesNo(SurveyQuestionView question, Object value) {
        String s = value instanceof Boolean b ? (b ? "yes" : "no") : value instanceof String str ? str.trim().toLowerCase(Locale.ROOT) : null;
        if (s == null) {
            throw invalid(question);
        }
        return switch (s) {
            case "" -> List.of();
            case "yes", "true" -> List.of("Yes");
            case "no", "false" -> List.of("No");
            default -> throw invalid(question);
        };
    }

    private static List<String> number(SurveyQuestionView question, Object value) {
        String s = value instanceof Number n ? n.toString() : value instanceof String str ? str.trim() : null;
        if (s == null) {
            throw invalid(question);
        }
        if (s.isEmpty()) {
            return List.of();
        }
        try {
            BigDecimal number = new BigDecimal(s.replace(',', '.'));
            if (number.abs().compareTo(new BigDecimal("1000000000000")) >= 0) {
                throw invalid(question);
            }
            if (question.numberMin() != null && number.compareTo(question.numberMin()) < 0) {
                throw ApplicationException.badRequest("The answer to \"" + question.label() + "\" must be at least "
                        + plain(question.numberMin()) + ".");
            }
            if (question.numberMax() != null && number.compareTo(question.numberMax()) > 0) {
                throw ApplicationException.badRequest("The answer to \"" + question.label() + "\" must be at most "
                        + plain(question.numberMax()) + ".");
            }
            return List.of(plain(number));
        } catch (NumberFormatException e) {
            throw invalid(question);
        }
    }

    private static List<String> date(SurveyQuestionView question, Object value) {
        if (!(value instanceof String s)) {
            throw invalid(question);
        }
        if (s.isBlank()) {
            return List.of();
        }
        String trimmed = s.trim();
        try {
            return List.of(switch (question.effectiveDateMode()) {
                case DATE -> LocalDate.parse(trimmed).toString();
                case TIME -> LocalTime.parse(trimmed).format(HOUR_MINUTE);
                // Sent as 2026-12-18T14:30 by the page; kept as "2026-12-18 14:30" so it reads well in emails and lists.
                case DATE_TIME -> LocalDateTime.parse(trimmed.replace(' ', 'T')).format(DATE_HOUR_MINUTE);
            });
        } catch (DateTimeParseException e) {
            throw invalid(question);
        }
    }

    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_HOUR_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static String plain(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }

    private static void mustBeAnOption(SurveyQuestionView question, String value) {
        if (!question.options().contains(value)) {
            throw ApplicationException.badRequest("Please choose one of the listed answers for: " + question.label());
        }
    }

    private static ApplicationException invalid(SurveyQuestionView question) {
        return ApplicationException.badRequest("That answer is not valid for: " + question.label());
    }

    /** The answers as lines of "Label: answer" in survey order, for emails and summaries. */
    public static List<String> summaryLines(Map<UUID, StoredAnswer> answers) {
        if (answers == null) {
            return List.of();
        }
        return answers.values().stream()
                .sorted(java.util.Comparator.comparingInt(StoredAnswer::order))
                .map(a -> a.label() + ": " + a.text().replaceAll("\\s+", " "))
                .toList();
    }
}
