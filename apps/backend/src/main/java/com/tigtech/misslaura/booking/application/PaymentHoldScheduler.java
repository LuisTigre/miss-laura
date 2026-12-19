package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.identity.application.TenantDirectory;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Frees the time of online bookings whose deposit did not arrive. Switched off in tests. */
@Component
class PaymentHoldScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentHoldScheduler.class);

    private final PaymentService payments;
    private final TenantDirectory tenants;
    private final boolean enabled;

    PaymentHoldScheduler(PaymentService payments, TenantDirectory tenants, @Value("${app.payments.scheduler-enabled:true}") boolean enabled) {
        this.payments = payments;
        this.tenants = tenants;
        this.enabled = enabled;
    }

    @Scheduled(initialDelay = 20_000, fixedDelayString = "${app.payments.poll-ms:60000}")
    void releaseExpiredHolds() {
        if (!enabled) {
            return;
        }
        for (java.util.UUID tenant : tenants.activeIds()) {
            try {
                int released = TenantContext.call(tenant, payments::releaseExpiredHolds);
                if (released > 0) {
                    log.info("Released {} unpaid booking(s) of business {}", released, tenant);
                }
            } catch (RuntimeException e) {
                log.warn("Could not release expired holds of business {}: {}", tenant, e.toString());
            }
        }
    }
}
