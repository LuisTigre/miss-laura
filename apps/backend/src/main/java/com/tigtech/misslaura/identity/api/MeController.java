package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.domain.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class MeController {

    @GetMapping("/api/me")
    public CurrentUser me(@AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        boolean owner = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
        return new CurrentUser(UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("email"), owner);
    }
}
