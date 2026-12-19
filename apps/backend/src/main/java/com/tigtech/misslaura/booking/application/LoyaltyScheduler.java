package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once a day: expires old points and gives birthday points. Switched off in tests; does nothing while the program is off. */
@Component
class LoyaltyScheduler {

    private static final Logger log = LoggerFactory.getLogger(LoyaltyScheduler.class);

    private final LoyaltyService loyalty;
    private final TenantDirectory tenants;
    private final boolean enabled;

    LoyaltyScheduler(LoyaltyService loyalty, TenantDirectory tenants, @Value("${app.loyalty.scheduler-enabled:true}") boolean enabled) {
        this.loyalty = loyalty;
        this.tenants = tenants;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${app.loyalty.cron:0 30 3 * * *}", zone = "Europe/Warsaw")
    void daily() {
        if (!enabled) {
            return;
        }
        for (java.util.UUID tenant : tenants.activeIds()) {
            try {
                TenantContext.run(tenant, loyalty::runDailyJobs);
            } catch (RuntimeException e) {
                log.warn("Daily loyalty jobs failed for business {}: {}", tenant, e.toString());
            }
        }
    }
}
