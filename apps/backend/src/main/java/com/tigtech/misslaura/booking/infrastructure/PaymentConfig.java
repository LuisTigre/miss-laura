package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.PaymentGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
class PaymentConfig {

    @Bean
    PaymentGateway paymentGateway(@Value("${app.payments.stripe.secret-key:}") String secretKey,
                                  @Value("${app.payments.stripe.webhook-secret:}") String webhookSecret,
                                  @Value("${app.payments.stripe.base-url:https://api.stripe.com}") String baseUrl) {
        if (secretKey == null || secretKey.isBlank()) {
            return new DisabledPaymentGateway();
        }
        return new StripePaymentGateway(RestClient.builder(), baseUrl, secretKey.trim(), webhookSecret);
    }
}
