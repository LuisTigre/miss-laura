package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.domain.BusinessRulesSource;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.domain.SurveyDirectory;
import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import com.tigtech.misslaura.scheduling.infrastructure.BusinessSettingsEntity;
import com.tigtech.misslaura.scheduling.infrastructure.BusinessSettingsRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneId;

@Service
public class BusinessSettingsService implements BusinessRulesSource {

    private final BusinessSettingsRepository repository;
    private final SurveyDirectory surveys;

    public BusinessSettingsService(BusinessSettingsRepository repository, SurveyDirectory surveys) {
        this.repository = repository;
        this.surveys = surveys;
    }

    @Transactional
    public BusinessSettings get() {
        return load().toDomain();
    }

    @Override
    @Transactional
    public RuleSet businessRules() {
        return get().ruleSet();
    }

    @Transactional
    public BusinessSettings update(BusinessSettings settings) {
        validate(settings);
        BusinessSettingsEntity entity = load();
        entity.apply(new BusinessSettings(
                settings.businessName().trim(),
                settings.timeZone().trim(),
                settings.slotIntervalMinutes(),
                settings.minNoticeMinutes(),
                settings.maxAdvanceDays(),
                settings.bufferMinutes(),
                settings.cancellationNoticeHours(),
                blankToNull(settings.bookingIntro()),
                blankToNull(settings.contactPhone()),
                blankToNull(settings.instagramHandle()),
                settings.showPrices(),
                settings.serviceSelection(),
                settings.defaultServiceId(),
                settings.timeOnlyDurationMinutes(),
                settings.askAgreedPrice(),
                settings.surveyId(),
                settings.paymentModes(),
                blankToNull(settings.manualPaymentInstructions()),
                blankToNull(settings.confirmationMessage()),
                blankToNull(settings.welcomeMessage())));
        return repository.save(entity).toDomain();
    }

    /** Gives a new business its settings, named after it. */
    @Transactional
    public void setUp(String businessName) {
        BusinessSettingsEntity entity = load();
        String name = businessName == null || businessName.isBlank() ? entity.getBusinessName() : businessName.trim();
        entity.setBusinessName(name.length() > 120 ? name.substring(0, 120) : name);
        repository.save(entity);
    }

    private BusinessSettingsEntity load() {
        return repository.findFirstBy().orElseGet(() -> TenantContext.business().isPresent() ? repository.save(new BusinessSettingsEntity()) : new BusinessSettingsEntity());
    }

    private void validate(BusinessSettings s) {
        if (s.paymentModes() == null || s.paymentModes().isEmpty()) {
            throw ApplicationException.badRequest("Choose at least one way to pay.");
        }
        if (s.surveyId() != null && !surveys.exists(s.surveyId())) {
            throw ApplicationException.badRequest("Survey not found.");
        }
        if (s.businessName() == null || s.businessName().isBlank()) {
            throw ApplicationException.badRequest("Business name is required.");
        }
        try {
            ZoneId.of(s.timeZone() == null ? "" : s.timeZone().trim());
        } catch (DateTimeException e) {
            throw ApplicationException.badRequest("Unknown time zone.");
        }
        if (s.slotIntervalMinutes() < 5 || s.slotIntervalMinutes() > 240) {
            throw ApplicationException.badRequest("Time slot interval must be between 5 and 240 minutes.");
        }
        if (s.minNoticeMinutes() < 0) {
            throw ApplicationException.badRequest("Minimum notice cannot be negative.");
        }
        if (s.maxAdvanceDays() < 1 || s.maxAdvanceDays() > 730) {
            throw ApplicationException.badRequest("Maximum advance must be between 1 and 730 days.");
        }
        if (s.bufferMinutes() < 0) {
            throw ApplicationException.badRequest("Buffer cannot be negative.");
        }
        if (s.cancellationNoticeHours() < 0) {
            throw ApplicationException.badRequest("Cancellation notice cannot be negative.");
        }
        if (s.serviceSelection() == null) {
            throw ApplicationException.badRequest("Choose how clients pick a service.");
        }
        if (s.timeOnlyDurationMinutes() < 1 || s.timeOnlyDurationMinutes() > 24 * 60) {
            throw ApplicationException.badRequest("The appointment length must be between 1 minute and 24 hours.");
        }
        if (s.serviceSelection() == ServiceSelection.PRESET && s.defaultServiceId() == null) {
            throw ApplicationException.badRequest("Choose the service that is always booked.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
