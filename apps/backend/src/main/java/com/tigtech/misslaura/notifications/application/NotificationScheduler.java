package com.tigtech.misslaura.notifications.application;

import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.tigtech.misslaura.notifications.infrastructure.NotificationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Wakes the dispatcher on a timer. Switched off in tests so they control when messages go out. */
@Component
class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationDispatcher dispatcher;
    private final TenantDirectory tenants;
    private final NotificationProperties properties;

    NotificationScheduler(NotificationDispatcher dispatcher, NotificationProperties properties, TenantDirectory tenants) {
        this.dispatcher = dispatcher;
        this.tenants = tenants;
        this.properties = properties;
    }

    @Scheduled(initialDelay = 15_000, fixedDelayString = "${app.notifications.poll-ms:30000}")
    void tick() {
        if (!properties.dispatcherEnabled()) {
            return;
        }
        for (java.util.UUID tenant : tenants.activeIds()) {
            try {
                TenantContext.run(tenant, dispatcher::dispatchDue);
            } catch (RuntimeException e) {
                log.warn("Sending messages failed for business {}: {}", tenant, e.toString());
            }
        }
    }
}
