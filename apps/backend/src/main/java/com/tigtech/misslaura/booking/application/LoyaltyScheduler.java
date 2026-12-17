package com.tigtech.misslaura.booking.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once a day: expires old points and gives birthday points. Switched off in tests; does nothing while the program is off. */
@Component
class LoyaltyScheduler {

    private final LoyaltyService loyalty;
    private final boolean enabled;

    LoyaltyScheduler(LoyaltyService loyalty, @Value("${app.loyalty.scheduler-enabled:true}") boolean enabled) {
        this.loyalty = loyalty;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${app.loyalty.cron:0 30 3 * * *}", zone = "Europe/Warsaw")
    void daily() {
        if (enabled) {
            loyalty.runDailyJobs();
        }
    }
}
