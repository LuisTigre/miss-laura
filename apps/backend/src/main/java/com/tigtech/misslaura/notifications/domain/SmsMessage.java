package com.tigtech.misslaura.notifications.domain;

/** {@code to} is a phone number in international format, for example +48511222333. */
public record SmsMessage(String to, String text) {
}
