package com.tigtech.misslaura.shared.storage;

import com.tigtech.misslaura.shared.domain.ApplicationException;

import java.util.Locale;

/** What an uploaded image is for; it names the file and is checked on upload. */
public enum ImageKind {
    LOGO, COVER, SERVICE;

    public static ImageKind parse(String value) {
        try {
            return ImageKind.valueOf(value == null ? "" : value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApplicationException.badRequest("Unknown image kind.");
        }
    }

    public String fileName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
