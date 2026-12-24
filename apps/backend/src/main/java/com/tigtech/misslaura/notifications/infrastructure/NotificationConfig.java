package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.CalendarGateway;
import com.tigtech.misslaura.notifications.domain.EmailSender;
import com.tigtech.misslaura.notifications.domain.SmsSender;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.springframework.beans.factory.ObjectProvider;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Clock;

@Configuration
class NotificationConfig {

    private static final Logger log = LoggerFactory.getLogger(NotificationConfig.class);

    @Bean
    EmailSender emailSender(@Value("${app.notifications.resend.api-key:}") String apiKey,
                            @Value("${app.notifications.resend.base-url:https://api.resend.com}") String baseUrl,
                            @Value("${app.notifications.mail-from:Miss Laura <onboarding@resend.dev>}") String from,
                            ObjectProvider<BusinessSettingsService> businessSettings) {
        if (apiKey == null || apiKey.isBlank()) {
            return new UnconfiguredEmailSender();
        }
        // Every business sends from the platform's address, under its own name.
        return new ResendEmailSender(RestClient.builder(), baseUrl, apiKey.trim(), from,
                () -> TenantContext.business().isPresent() ? businessSettings.getObject().get().businessName() : null);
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

    @Bean
    CalendarGateway calendarGateway(@Value("${app.notifications.google.service-account-json:}") String serviceAccountJson,
                                    @Value("${app.notifications.google.calendar-id:}") String calendarId,
                                    @Value("${app.notifications.google.api-base-url:https://www.googleapis.com}") String apiBaseUrl,
                                    Clock clock) {
        if (serviceAccountJson == null || serviceAccountJson.isBlank() || calendarId == null || calendarId.isBlank()) {
            return new UnconfiguredCalendarGateway();
        }
        try {
            return new GoogleCalendarGateway(RestClient.builder(), apiBaseUrl, GoogleServiceAccount.parse(serviceAccountJson), calendarId.trim(), clock);
        } catch (RuntimeException e) {
            log.warn("Google Calendar sync is off because GOOGLE_SERVICE_ACCOUNT_JSON could not be read: {}", e.getMessage());
            return new UnconfiguredCalendarGateway();
        }
    }

    @Bean
    GoogleOAuthProperties googleOAuthProperties(@Value("${app.google.oauth.client-id:}") String clientId,
                                                @Value("${app.google.oauth.client-secret:}") String clientSecret,
                                                @Value("${app.google.oauth.token-encryption-key:}") String encryptionKey,
                                                @Value("${app.google.oauth.redirect-uri:}") String redirectUri,
                                                @Value("${app.google.oauth.auth-url:https://accounts.google.com/o/oauth2/v2/auth}") String authUrl,
                                                @Value("${app.google.oauth.token-url:https://oauth2.googleapis.com/token}") String tokenUrl,
                                                @Value("${app.google.oauth.revoke-url:https://oauth2.googleapis.com/revoke}") String revokeUrl,
                                                @Value("${app.notifications.google.api-base-url:https://www.googleapis.com}") String apiBaseUrl) {
        return new GoogleOAuthProperties(clientId.trim(), clientSecret.trim(), encryptionKey.trim(), redirectUri.trim(), authUrl, tokenUrl, revokeUrl, apiBaseUrl);
    }

    @Bean
    GoogleOAuthClient googleOAuthClient(GoogleOAuthProperties properties) {
        return new GoogleOAuthClient(RestClient.builder(), properties);
    }

    @Bean
    OwnCalendarFactory ownCalendarFactory(GoogleOAuthProperties properties) {
        return (calendarId, tokens) -> new GoogleCalendarGateway(RestClient.builder(), properties.apiBaseUrl(), calendarId, tokens);
    }
}
