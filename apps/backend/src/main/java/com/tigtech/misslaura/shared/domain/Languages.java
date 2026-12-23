package com.tigtech.misslaura.shared.domain;

import java.util.List;
import java.util.Locale;

/** The languages the app speaks: English, Portuguese and Polish, as two-letter codes. */
public final class Languages {

    public static final List<String> SUPPORTED = List.of("en", "pt", "pl");

    private Languages() {
    }

    /** "pl-PL", "PT" or "pt_BR" give "pl" or "pt"; null, blank or a language the app does not speak gives null. */
    public static String supportedOrNull(String language) {
        if (language == null || language.isBlank()) {
            return null;
        }
        String base = language.trim().toLowerCase(Locale.ROOT);
        base = base.length() > 2 ? base.substring(0, 2) : base;
        return SUPPORTED.contains(base) ? base : null;
    }
}
