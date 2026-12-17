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

    /** Signed in with Supabase, but not the owner. */
    public static RequestPostProcessor customer() {
        return jwt().jwt(j -> j.subject(CUSTOMER_ID).claim("email", "client@example.com"))
                .authorities(new SimpleGrantedAuthority("ROLE_AUTHENTICATED"));
    }
}
