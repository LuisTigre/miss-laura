package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.application.AccountService;
import com.tigtech.misslaura.identity.application.TenantAdminService;
import com.tigtech.misslaura.identity.domain.TenantView;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** An invitation to run a business: anyone with the link can see whose it is; accepting needs the invited account. */
@RestController
public class InviteController {

    public record InvitationResponse(String businessName, String businessSlug, String email, String language) {
        static InvitationResponse from(TenantView t) {
            return new InvitationResponse(t.name(), t.slug(), null, null);
        }

        static InvitationResponse from(TenantAdminService.Invitation i) {
            return new InvitationResponse(i.business().name(), i.business().slug(), i.email(), i.language());
        }
    }

    public record PasswordBody(String password) {
    }

    public record StartedResponse(String email) {
    }

    private final TenantAdminService service;
    private final AccountService accounts;

    public InviteController(TenantAdminService service, AccountService accounts) {
        this.service = service;
        this.accounts = accounts;
    }

    @GetMapping("/api/public/invites/{inviteToken}")
    @Operation(summary = "The business an invitation is for, the invited email and the language to show")
    public InvitationResponse invitation(@PathVariable String inviteToken) {
        return InvitationResponse.from(service.invitationDetails(inviteToken));
    }

    @PostMapping("/api/public/invites/{inviteToken}/password")
    @Operation(summary = "Make the invited person's account with the password she chose, and make her the owner")
    public StartedResponse start(@PathVariable String inviteToken, @RequestBody PasswordBody body) {
        return new StartedResponse(accounts.startWithPassword(inviteToken, body.password()));
    }

    @PostMapping("/api/invites/{inviteToken}/accept")
    @Operation(summary = "Run this business with the signed-in account (it must use the invited email)")
    public InvitationResponse accept(@PathVariable String inviteToken, @AuthenticationPrincipal Jwt jwt) {
        return InvitationResponse.from(service.accept(inviteToken, UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("email")));
    }
}
