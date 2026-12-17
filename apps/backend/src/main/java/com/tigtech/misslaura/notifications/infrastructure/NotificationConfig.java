package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.EmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
class NotificationConfig {

    @Bean
    EmailSender emailSender(@Value("${app.notifications.resend.api-key:}") String apiKey,
                            @Value("${app.notifications.resend.base-url:https://api.resend.com}") String baseUrl,
                            @Value("${app.notifications.mail-from:Miss Laura <onboarding@resend.dev>}") String from) {
        if (apiKey == null || apiKey.isBlank()) {
            return new UnconfiguredEmailSender();
        }
        return new ResendEmailSender(RestClient.builder(), baseUrl, apiKey.trim(), from);
    }
}
