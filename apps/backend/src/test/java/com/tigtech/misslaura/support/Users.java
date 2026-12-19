package com.tigtech.misslaura.support;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** Signed-in users for MockMvc tests. */
public final class Users {

    private static final String OWNER_ID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
    private static final String CUSTOMER_ID = "0b2f3a54-3f6a-4d0b-9d5a-6a1f8c1b9e11";

    private Users() {
    }

    public static RequestPostProcessor owner() {
        return jwt().jwt(j -> j.subject(OWNER_ID).claim("email", "laura@example.com"))
                .authorities(new SimpleGrantedAuthority("ROLE_AUTHENTICATED"), new SimpleGrantedAuthority("ROLE_OWNER"));
    }

    /** Runs the platform (listed in app.platform.admin-emails), runs no business. */
    public static RequestPostProcessor admin() {
        return signedIn("5d0c1f0e-1d3b-4b8a-9a55-2a8f3c1e0a01", "admin@example.com");
    }

    /** Any Supabase account, by id and email. */
    public static RequestPostProcessor signedIn(String id, String email) {
        return jwt().jwt(j -> j.subject(id).claim("email", email)).authorities(new SimpleGrantedAuthority("ROLE_AUTHENTICATED"));
    }

    /** Signed in with Supabase, but not the owner. */
    public static RequestPostProcessor customer() {
        return jwt().jwt(j -> j.subject(CUSTOMER_ID).claim("email", "client@example.com"))
                .authorities(new SimpleGrantedAuthority("ROLE_AUTHENTICATED"));
    }
}
