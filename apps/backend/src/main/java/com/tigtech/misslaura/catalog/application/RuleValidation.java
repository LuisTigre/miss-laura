package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.SurveyDirectory;
import com.tigtech.misslaura.shared.domain.ApplicationException;

/** Range checks for the rule fields of a group, link or client. */
public final class RuleValidation {

    private RuleValidation() {
    }

    /** The range checks, plus: the survey must exist. */
    public static void validate(RuleSet r, SurveyDirectory surveys) {
        validate(r);
        if (r != null && r.surveyId() != null && !surveys.exists(r.surveyId())) {
            throw ApplicationException.badRequest("Survey not found.");
        }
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
        if (r.surveyId() != null && Boolean.TRUE.equals(r.noSurvey())) {
            throw ApplicationException.badRequest("Choose a survey or \"no survey\", not both.");
        }
        if (r.paymentModes() != null && r.paymentModes().isEmpty()) {
            throw ApplicationException.badRequest("Choose at least one way to pay.");
        }
        if (r.depositCents() != null && r.depositCents() < 0) {
            throw ApplicationException.badRequest("Deposit cannot be negative.");
        }
        if (r.timeOnlyDurationMinutes() != null && (r.timeOnlyDurationMinutes() < 1 || r.timeOnlyDurationMinutes() > 24 * 60)) {
            throw ApplicationException.badRequest("The appointment length must be between 1 minute and 24 hours.");
        }
    }
}
