package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.EmailSender;
import com.tigtech.misslaura.notifications.domain.SmsSender;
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

    @Bean
    SmsSender smsSender(@Value("${app.notifications.sms.token:}") String token,
                        @Value("${app.notifications.sms.base-url:https://api.smsapi.pl}") String baseUrl,
                        @Value("${app.notifications.sms.sender-name:}") String senderName) {
        if (token == null || token.isBlank()) {
            return new UnconfiguredSmsSender();
        }
        return new SmsApiSender(RestClient.builder(), baseUrl, token.trim(), senderName);
    }
}
