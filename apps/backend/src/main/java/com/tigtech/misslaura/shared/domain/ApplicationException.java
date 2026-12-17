package com.tigtech.misslaura.shared.domain;

/** A business-rule failure that maps to an HTTP status; the message is safe to show to a client. */
public class ApplicationException extends RuntimeException {

    private final int status;

    protected ApplicationException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }

    public static ApplicationException badRequest(String message) {
        return new ApplicationException(400, message);
    }

    public static ApplicationException forbidden(String message) {
        return new ApplicationException(403, message);
    }

    public static ApplicationException notFound(String message) {
        return new ApplicationException(404, message);
    }

    public static ApplicationException unavailable(String message) {
        return new ApplicationException(503, message);
    }

    public static ApplicationException conflict(String message) {
        return new ApplicationException(409, message);
    }
}
