package com.tigtech.misslaura.shared.storage;

import com.tigtech.misslaura.shared.domain.ApplicationException;

import java.nio.charset.StandardCharsets;

/** The image formats accepted on upload, recognised by their first bytes rather than by what the browser claims. */
public enum ImageFormat {
    WEBP("image/webp", "webp"), PNG("image/png", "png"), JPEG("image/jpeg", "jpg");

    public static final int MAX_BYTES = 3 * 1024 * 1024;

    private final String contentType;
    private final String extension;

    ImageFormat(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    public String contentType() {
        return contentType;
    }

    public String extension() {
        return extension;
    }

    public static ImageFormat detect(byte[] b) {
        if (b == null || b.length == 0) {
            throw ApplicationException.badRequest("The image is empty.");
        }
        if (b.length > MAX_BYTES) {
            throw ApplicationException.badRequest("The image is too large (3 MB at most).");
        }
        if (b.length >= 12 && "RIFF".equals(ascii(b, 0, 4)) && "WEBP".equals(ascii(b, 8, 4))) {
            return WEBP;
        }
        if (b.length >= 8 && (b[0] & 0xff) == 0x89 && "PNG".equals(ascii(b, 1, 3))) {
            return PNG;
        }
        if (b.length >= 3 && (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8 && (b[2] & 0xff) == 0xff) {
            return JPEG;
        }
        throw ApplicationException.badRequest("Use a JPG, PNG or WebP image.");
    }

    private static String ascii(byte[] b, int from, int length) {
        return new String(b, from, length, StandardCharsets.US_ASCII);
    }
}
