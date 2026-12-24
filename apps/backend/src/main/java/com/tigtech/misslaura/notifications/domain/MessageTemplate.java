package com.tigtech.misslaura.notifications.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The editable texts of the confirmation email. They are plain text with four placeholders: {@code {firstName}},
 * {@code {date}}, {@code {time}} and {@code {linkName}}. Anything else in braces is left exactly as written, and a
 * value that itself looks like a placeholder is never expanded again.
 */
public final class MessageTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(firstName|date|time|linkName)}");

    private MessageTemplate() {
    }

    public static String render(String template, String firstName, String date, String time, String linkName) {
        if (template == null) {
            return "";
        }
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value = switch (matcher.group(1)) {
                case "firstName" -> firstName;
                case "date" -> date;
                case "time" -> time;
                default -> linkName;
            };
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? "" : value));
        }
        matcher.appendTail(out);
        return out.toString().trim();
    }
}
