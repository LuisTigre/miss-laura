package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.application.TenantAdminService;
import com.tigtech.misslaura.identity.domain.TenantView;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** An invitation to run a business: anyone with the link can see whose it is; accepting needs the invited account. */
@RestController
public class InviteController {

    public record InvitationResponse(String businessName, String businessSlug) {
        static InvitationResponse from(TenantView t) {
            return new InvitationResponse(t.name(), t.slug());
        }
    }

    private final TenantAdminService service;

    public InviteController(TenantAdminService service) {
        this.service = service;
    }

    @GetMapping("/api/public/invites/{inviteToken}")
    @Operation(summary = "The business an invitation is for")
    public InvitationResponse invitation(@PathVariable String inviteToken) {
        return InvitationResponse.from(service.invitation(inviteToken));
    }

    @PostMapping("/api/invites/{inviteToken}/accept")
    @Operation(summary = "Run this business with the signed-in account (it must use the invited email)")
    public InvitationResponse accept(@PathVariable String inviteToken, @AuthenticationPrincipal Jwt jwt) {
        return InvitationResponse.from(service.accept(inviteToken, UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("email")));
    }
}
