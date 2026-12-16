package com.tigtech.misslaura.identity.domain;

import java.util.UUID;

/** The signed-in Supabase user, as read from the access token. */
public record CurrentUser(UUID id, String email) {
}
