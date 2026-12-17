package com.tigtech.misslaura.booking.domain;

import java.time.Instant;
import java.util.UUID;

public record ClientView(UUID id, String fullName, String phone, String email, String instagram, String notes, Instant createdAt) {
}
