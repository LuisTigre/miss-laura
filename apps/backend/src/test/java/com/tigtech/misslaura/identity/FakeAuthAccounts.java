package com.tigtech.misslaura.identity;

import com.tigtech.misslaura.identity.application.AuthAccounts;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Sign-in accounts kept in memory instead of Supabase. */
public class FakeAuthAccounts implements AuthAccounts {

    public final Map<String, String> passwords = new HashMap<>();

    @Override
    public boolean configured() {
        return true;
    }

    @Override
    public UUID createConfirmedAccount(String email, String password) {
        if (passwords.containsKey(email)) {
            throw new AccountExistsException();
        }
        passwords.put(email, password);
        return UUID.randomUUID();
    }

    @Override
    public Optional<String> passwordResetCode(String email) {
        return passwords.containsKey(email) ? Optional.of("code-for-" + email.hashCode()) : Optional.empty();
    }
}
