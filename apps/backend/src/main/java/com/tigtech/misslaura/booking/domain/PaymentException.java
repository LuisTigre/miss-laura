package com.tigtech.misslaura.booking.domain;

/** The payment provider could not do what was asked, or sent something that cannot be trusted. */
public class PaymentException extends RuntimeException {

    public PaymentException(String message) {
        super(message);
    }

    public PaymentException(String message, Throwable cause) {
        super(message, cause);
    }
}
