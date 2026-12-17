package com.tigtech.misslaura.notifications.domain;

public record EmailMessage(String to, String subject, String html, String text, String replyTo) {
}
