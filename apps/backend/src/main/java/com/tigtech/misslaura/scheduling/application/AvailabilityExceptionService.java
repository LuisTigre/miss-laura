package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.AvailabilityException;
import com.tigtech.misslaura.scheduling.domain.ExceptionKind;
import com.tigtech.misslaura.scheduling.infrastructure.AvailabilityExceptionEntity;
import com.tigtech.misslaura.scheduling.infrastructure.AvailabilityExceptionRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Date-specific exceptions to the weekly base schedule: days off, modified hours and extra shifts. */
@Service
public class AvailabilityExceptionService {

    private final AvailabilityExceptionRepository repository;
    private final StaffService staff;

    public AvailabilityExceptionService(AvailabilityExceptionRepository repository, StaffService staff) {
        this.repository = repository;
        this.staff = staff;
    }

    /** Exceptions of {@code staffId} (default staff member when null) with a date from {@code from} to {@code to}, both included. */
    @Transactional
    public List<AvailabilityException> between(UUID staffId, LocalDate from, LocalDate to) {
        return repository.findByStaffIdAndDateBetweenOrderByDateAscStartTimeAsc(staff.resolve(staffId), from, to).stream()
                .map(AvailabilityExceptionEntity::toView)
                .toList();
    }

    @Transactional
    public AvailabilityException create(UUID staffId, LocalDate date, ExceptionKind kind, LocalTime start, LocalTime end, String reason) {
        UUID resolved = staff.resolve(staffId);
        try {
            new AvailabilityException(null, resolved, date, kind, start, end, null);
        } catch (IllegalArgumentException e) {
            throw ApplicationException.badRequest(kind == ExceptionKind.DAY_OFF
                    ? "A day off has no hours."
                    : "Give a start time and a later end time.");
        }

        List<AvailabilityExceptionEntity> sameDay = repository.findByStaffIdAndDateOrderByStartTimeAsc(resolved, date);
        if (kind == ExceptionKind.DAY_OFF) {
            if (sameDay.stream().anyMatch(e -> e.getKind() == ExceptionKind.DAY_OFF)) {
                throw ApplicationException.conflict("That day is already marked as a day off.");
            }
        } else {
            boolean overlaps = sameDay.stream()
                    .filter(e -> e.getKind() == kind)
                    .anyMatch(e -> start.isBefore(e.getEndTime()) && e.getStartTime().isBefore(end));
            if (overlaps) {
                throw ApplicationException.conflict("That overlaps hours already set for this date.");
            }
        }

        AvailabilityExceptionEntity entity = new AvailabilityExceptionEntity();
        entity.setStaffId(resolved);
        entity.setDate(date);
        entity.setKind(kind);
        entity.setStartTime(start);
        entity.setEndTime(end);
        entity.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        return repository.save(entity).toView();
    }

    @Transactional
    public void delete(UUID id) {
        if (!repository.existsById(id)) {
            throw ApplicationException.notFound("Exception not found.");
        }
        repository.deleteById(id);
    }
}
