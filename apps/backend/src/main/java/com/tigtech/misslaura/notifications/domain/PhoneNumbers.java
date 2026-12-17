package com.tigtech.misslaura.notifications.domain;

/** Turns what a client typed into a number a text message provider accepts. Poland is the default country. */
public final class PhoneNumbers {

    private static final String DEFAULT_COUNTRY_CODE = "48";

    private PhoneNumbers() {
    }

    /** Returns the number as +<digits>, or null when it does not look like a real phone number. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        boolean international = trimmed.startsWith("+");
        String digits = trimmed.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (!international && digits.startsWith("00")) {
            digits = digits.substring(2);
            international = true;
        }
        if (!international) {
            String national = digits.startsWith("0") ? digits.substring(1) : digits;
            if (national.length() != 9) {
                return null;
            }
            digits = DEFAULT_COUNTRY_CODE + national;
        }
        if (digits.length() < 9 || digits.length() > 15 || digits.startsWith("0")) {
            return null;
        }
        return "+" + digits;
    }
}
