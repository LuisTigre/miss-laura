package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.application.PlatformAdmins;
import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.identity.domain.CurrentUser;
import com.tigtech.misslaura.identity.domain.TenantView;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class MeController {

    private final TenantDirectory directory;
    private final PlatformAdmins admins;

    public MeController(TenantDirectory directory, PlatformAdmins admins) {
        this.directory = directory;
        this.admins = admins;
    }

    @GetMapping("/api/me")
    public CurrentUser me(@AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        boolean ownerRole = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
        UUID id = UUID.fromString(jwt.getSubject());
        String email = jwt.getClaimAsString("email");
        TenantView business = directory.forUser(id, email, ownerRole).filter(TenantView::active).orElse(null);
        return new CurrentUser(id, email, business != null, admins.isAdmin(email), business);
    }
}
