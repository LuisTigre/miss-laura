package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/payments")
@Tag(name = "Public payments")
@SecurityRequirements
public class PublicPaymentController {

    private final PaymentService payments;

    public PublicPaymentController(PaymentService payments) {
        this.payments = payments;
    }

    public record PaymentConfig(boolean onlinePayments, int holdMinutes) {
    }

    @GetMapping("/config")
    @Operation(summary = "Whether deposits are paid online on this site")
    public PaymentConfig config() {
        return new PaymentConfig(payments.onlineEnabled(), (int) payments.hold().toMinutes());
    }

    @PostMapping("/stripe/webhook")
    @Operation(summary = "Stripe calls this when a checkout is paid or expires; the signature is checked")
    public ResponseEntity<String> stripeWebhook(@RequestBody String payload,
                                                @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        payments.handleWebhook(payload, signature);
        return ResponseEntity.ok("ok");
    }
}
