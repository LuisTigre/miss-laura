package com.tigtech.misslaura.identity.domain;

import java.time.Instant;
import java.util.UUID;

/** A request to join, as the admin sees it. */
public record SignupRequestView(UUID id, String name, String businessName, String businessType, String email, String phone,
                                String language, String message, String status, Instant createdAt) {
}
