package com.tigtech.misslaura.booking.domain;

import com.tigtech.misslaura.catalog.domain.RuleSet;

import java.time.Instant;
import java.util.UUID;

public record ClientView(
        UUID id,
        String fullName,
        String phone,
        String email,
        String instagram,
        String notes,
        Instant createdAt,
        UUID groupId,
        boolean bookingBlocked,
        RuleSet rules,
        boolean marketingConsent,
        Instant marketingConsentAt,
        ConsentSource marketingConsentSource,
        Integer birthdayMonth,
        Integer birthdayDay
) {
}
