package com.tigtech.misslaura.booking.domain;

import java.util.regex.Pattern;

/** Cleaning and checking the phone and email a client leaves. */
public final class ContactDetails {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9]{7,15}$");

    private ContactDetails() {
    }

    /** Keeps digits and a leading plus; "+48 600-100-200" becomes "+48600100200". Null for blank input. */
    public static String normalizePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        String digits = trimmed.replaceAll("[^0-9]", "");
        return trimmed.startsWith("+") ? "+" + digits : digits;
    }

    public static boolean isValidPhone(String normalized) {
        return normalized != null && PHONE.matcher(normalized).matches();
    }

    public static String normalizeEmail(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.length() <= 200 && EMAIL.matcher(email).matches();
    }
}
