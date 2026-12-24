package com.tigtech.misslaura.identity.api;

import com.tigtech.misslaura.identity.application.SignupService;
import com.tigtech.misslaura.identity.domain.SignupRequestView;
import com.tigtech.misslaura.identity.domain.TenantSummary;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Requests to join: anyone sends one from the public page; the platform admin approves or dismisses it. */
@RestController
public class SignupController {

    /** {@code website} is a field people never see: a form that fills it in is a bot, and is thanked but not stored. */
    public record SignupBody(String name, String businessName, String businessType, String email, String phone, String language,
                             String message, String website) {
    }

    public record ApproveBody(String slug) {
    }

    private final SignupService service;

    public SignupController(SignupService service) {
        this.service = service;
    }

    @PostMapping("/api/public/signups")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ask to join the platform with a business; the admin answers by email")
    public void submit(@RequestBody SignupBody body) {
        if (body.website() != null && !body.website().isBlank()) {
            return;
        }
        service.submit(new SignupService.Submission(body.name(), body.businessName(), body.businessType(), body.email(), body.phone(),
                body.language(), body.message()));
    }

    @GetMapping("/api/admin/signups")
    @Operation(summary = "Requests to join that are waiting for an answer, newest first")
    public List<SignupRequestView> pending() {
        return service.pending();
    }

    @PostMapping("/api/admin/signups/{id}/approve")
    @Operation(summary = "Make the business at this address and email its owner the invitation, in her language")
    public TenantSummary approve(@PathVariable UUID id, @RequestBody ApproveBody body) {
        return service.approve(id, body.slug());
    }

    @PostMapping("/api/admin/signups/{id}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Close a request without making a business")
    public void dismiss(@PathVariable UUID id) {
        service.dismiss(id);
    }
}
