package com.tigtech.misslaura.identity.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** The people who run the platform: they add businesses and invite their owners. Set with PLATFORM_ADMIN_EMAILS. */
@Component
public class PlatformAdmins {

    private final Set<String> emails;

    public PlatformAdmins(@Value("${app.platform.admin-emails:}") String emails) {
        this.emails = Arrays.stream(emails.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    }

    /** Their addresses, to tell them about a new request to join. */
    public Set<String> emails() {
        return emails;
    }

    public boolean isAdmin(String email) {
        return email != null && emails.contains(email.trim().toLowerCase(Locale.ROOT));
    }
}
