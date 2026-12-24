package com.tigtech.misslaura.shared.events;

/** Someone asked to choose a new password; the notifications module emails them the link, in their language. */
public record PasswordResetRequested(String email, String resetUrl, String language) {
}
