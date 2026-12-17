package com.tigtech.misslaura.booking.application;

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
    private final boolean enabled;

    PaymentHoldScheduler(PaymentService payments, @Value("${app.payments.scheduler-enabled:true}") boolean enabled) {
        this.payments = payments;
        this.enabled = enabled;
    }

    @Scheduled(initialDelay = 20_000, fixedDelayString = "${app.payments.poll-ms:60000}")
    void releaseExpiredHolds() {
        if (!enabled) {
            return;
        }
        try {
            int released = payments.releaseExpiredHolds();
            if (released > 0) {
                log.info("Released {} unpaid booking(s)", released);
            }
        } catch (RuntimeException e) {
            log.warn("Could not release expired holds: {}", e.toString());
        }
    }
}
