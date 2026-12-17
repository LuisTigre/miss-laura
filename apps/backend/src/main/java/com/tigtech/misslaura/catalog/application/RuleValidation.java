package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.shared.domain.ApplicationException;

/** Range checks for the rule fields of a group, link or client. */
public final class RuleValidation {

    private RuleValidation() {
    }

    public static void validate(RuleSet r) {
        if (r == null) {
            return;
        }
        if (r.minNoticeMinutes() != null && r.minNoticeMinutes() < 0) {
            throw ApplicationException.badRequest("Minimum notice cannot be negative.");
        }
        if (r.maxAdvanceDays() != null && (r.maxAdvanceDays() < 1 || r.maxAdvanceDays() > 730)) {
            throw ApplicationException.badRequest("Maximum advance must be between 1 and 730 days.");
        }
        if (r.cancellationNoticeHours() != null && r.cancellationNoticeHours() < 0) {
            throw ApplicationException.badRequest("Cancellation notice cannot be negative.");
        }
        if (r.bufferMinutes() != null && r.bufferMinutes() < 0) {
            throw ApplicationException.badRequest("Buffer cannot be negative.");
        }
        if (r.timeOnlyDurationMinutes() != null && (r.timeOnlyDurationMinutes() < 1 || r.timeOnlyDurationMinutes() > 24 * 60)) {
            throw ApplicationException.badRequest("The appointment length must be between 1 minute and 24 hours.");
        }
    }
}
