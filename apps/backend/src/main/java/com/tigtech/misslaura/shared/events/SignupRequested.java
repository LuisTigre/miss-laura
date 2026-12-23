package com.tigtech.misslaura.shared.events;

import java.util.Set;

/** Someone asked to join from the public page; the notifications module thanks them and tells the admins. */
public record SignupRequested(String name, String businessName, String businessType, String email, String phone, String message,
                              String language, Set<String> adminEmails, String adminUrl) {
}
