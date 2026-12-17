package com.tigtech.misslaura.notifications.application;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class NotificationTestConfig {

    @Bean
    @Primary
    RecordingEmailSender recordingEmailSender() {
        return new RecordingEmailSender();
    }

    @Bean
    @Primary
    RecordingSmsSender recordingSmsSender() {
        return new RecordingSmsSender();
    }

    @Bean
    @Primary
    RecordingCalendarGateway recordingCalendarGateway() {
        return new RecordingCalendarGateway();
    }
}
