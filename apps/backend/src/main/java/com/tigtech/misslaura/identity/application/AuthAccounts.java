package com.tigtech.misslaura.identity.application;

import java.util.Optional;
import java.util.UUID;

/** The sign-in accounts (Supabase Auth), reached with the server's own key. */
public interface AuthAccounts {

    /** False until the server has the key to manage accounts. */
    boolean configured();

    /**
     * Makes an account with this email and password, already confirmed: the person proved the address by opening the
     * link sent to it.
     *
     * @throws AccountExistsException when an account with this email is already there
     */
    UUID createConfirmedAccount(String email, String password);

    /** A one-time code that lets the owner of this email choose a new password; empty when there is no such account. */
    Optional<String> passwordResetCode(String email);

    /** There is already an account with this email. */
    final class AccountExistsException extends RuntimeException {
        public AccountExistsException() {
            super("account exists");
        }
    }
}
