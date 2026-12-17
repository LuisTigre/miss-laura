package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.BusinessSettings;
import com.tigtech.misslaura.scheduling.infrastructure.BusinessSettingsEntity;
import com.tigtech.misslaura.scheduling.infrastructure.BusinessSettingsRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneId;

@Service
public class BusinessSettingsService {

    private final BusinessSettingsRepository repository;

    public BusinessSettingsService(BusinessSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public BusinessSettings get() {
        return load().toDomain();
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
                blankToNull(settings.instagramHandle())));
        return repository.save(entity).toDomain();
    }

    private BusinessSettingsEntity load() {
        return repository.findFirstBy().orElseGet(() -> repository.save(new BusinessSettingsEntity()));
    }

    private static void validate(BusinessSettings s) {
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
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
