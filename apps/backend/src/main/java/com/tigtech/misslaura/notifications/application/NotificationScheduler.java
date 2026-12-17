package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.notifications.infrastructure.NotificationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Wakes the dispatcher on a timer. Switched off in tests so they control when messages go out. */
@Component
class NotificationScheduler {

    private final NotificationDispatcher dispatcher;
    private final NotificationProperties properties;

    NotificationScheduler(NotificationDispatcher dispatcher, NotificationProperties properties) {
        this.dispatcher = dispatcher;
        this.properties = properties;
    }

    @Scheduled(initialDelay = 15_000, fixedDelayString = "${app.notifications.poll-ms:30000}")
    void tick() {
        if (properties.dispatcherEnabled()) {
            dispatcher.dispatchDue();
        }
    }
}
