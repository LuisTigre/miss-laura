package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.application.TenantAdminService;
import com.tigtech.misslaura.identity.domain.TenantSummary;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** For the people who run the platform (PLATFORM_ADMIN_EMAILS): businesses and their owners' invitations. */
@RestController
@RequestMapping("/api/admin/tenants")
public class AdminTenantController {

    public record CreateBody(String name, String slug, String ownerEmail, String language) {
    }

    public record InviteBody(String email, String language) {
    }

    public record ActiveBody(boolean active) {
    }

    private final TenantAdminService service;

    public AdminTenantController(TenantAdminService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Every business on the platform")
    public List<TenantSummary> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a business and email its owner an invitation")
    public TenantSummary create(@RequestBody CreateBody body) {
        return service.create(body.name(), body.slug(), body.ownerEmail(), body.language());
    }

    @PostMapping("/{id}/invites")
    @Operation(summary = "Send another invitation to run this business")
    public TenantSummary invite(@PathVariable UUID id, @RequestBody InviteBody body) {
        return service.invite(id, body.email(), body.language());
    }

    @PutMapping("/{id}/active")
    @Operation(summary = "Switch a business on or off; a business that is off takes no bookings and its owner cannot sign in")
    public TenantSummary setActive(@PathVariable UUID id, @RequestBody ActiveBody body) {
        return service.setActive(id, body.active());
    }
}
