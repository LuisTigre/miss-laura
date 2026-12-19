package com.tigtech.misslaura.identity.domain;

import java.util.UUID;

/**
 * The signed-in Supabase user, as read from the access token. {@code owner} is true when they run a business, which is
 * then {@code business}; {@code admin} is true for the people who run the platform itself.
 */
public record CurrentUser(UUID id, String email, boolean owner, boolean admin, TenantView business) {
}
