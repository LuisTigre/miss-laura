package com.tigtech.misslaura.identity.domain;

import java.util.UUID;

/** The signed-in Supabase user, as read from the access token. {@code owner} is true for the salon owner. */
public record CurrentUser(UUID id, String email, boolean owner) {
}
