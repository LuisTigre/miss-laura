package com.tigtech.misslaura.notifications.api;

import com.tigtech.misslaura.notifications.application.GoogleConnectionService;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Optional;
import java.util.UUID;

/**
 * Where Google sends the owner's browser back after the consent page. No sign-in token comes with that redirect: the
 * signed, short-lived state says which business asked. The owner is then sent back to Settings › Notifications.
 */
@RestController
@Hidden
public class GoogleCallbackController {

    private final GoogleConnectionService connections;
    private final String publicUrl;

    public GoogleCallbackController(GoogleConnectionService connections, @Value("${app.public-url}") String publicUrl) {
        this.connections = connections;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @GetMapping("/api/integrations/google/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code, @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error) {
        Optional<UUID> tenant = connections.tenantOf(state);
        if (tenant.isEmpty()) {
            return back(false, "expired");
        }
        if (error != null || code == null || code.isBlank()) {
            return back(false, "access_denied".equals(error) ? "denied" : "google");
        }
        GoogleConnectionService.Outcome outcome = TenantContext.call(tenant.get(), () -> connections.complete(code));
        return back(outcome.ok(), outcome.reason());
    }

    private ResponseEntity<Void> back(boolean ok, String reason) {
        UriComponentsBuilder url = UriComponentsBuilder.fromUriString(publicUrl + "/settings").queryParam("tab", "notifications")
                .queryParam("google", ok ? "connected" : "error");
        if (!ok && reason != null) {
            url.queryParam("reason", reason);
        }
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, url.build().toUriString()).build();
    }
}
