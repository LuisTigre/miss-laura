package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.application.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** "Forgot your password?": the answer is the same whether or not the account exists. */
@RestController
public class PasswordResetController {

    public record ResetBody(String email, String language) {
    }

    private final AccountService accounts;

    public PasswordResetController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/api/public/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Email a link to choose a new password, in the given language (en, pt or pl)")
    public void request(@RequestBody ResetBody body) {
        accounts.requestPasswordReset(body.email(), body.language());
    }
}
