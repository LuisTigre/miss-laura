package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.TimeBlockView;
import com.tigtech.misslaura.scheduling.infrastructure.CalendarRepository;
import com.tigtech.misslaura.scheduling.infrastructure.TimeBlockEntity;
import com.tigtech.misslaura.scheduling.infrastructure.TimeBlockRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Time off. A block with no calendar closes the whole business; with a calendar, only that calendar is off. */
@Service
public class TimeBlockService {

    private final TimeBlockRepository repository;
    private final CalendarRepository calendars;

    public TimeBlockService(TimeBlockRepository repository, CalendarRepository calendars) {
        this.repository = repository;
        this.calendars = calendars;
    }

    @Transactional(readOnly = true)
    public List<TimeBlockView> overlapping(Instant from, Instant to) {
        return repository.findOverlapping(from, to).stream().map(TimeBlockEntity::toView).toList();
    }

    /** The time off that applies to one calendar: the whole-business blocks and that calendar's own. */
    @Transactional(readOnly = true)
    public List<TimeBlockView> overlappingForCalendar(Instant from, Instant to, UUID calendarId) {
        return repository.findOverlappingForCalendar(from, to, calendarId).stream().map(TimeBlockEntity::toView).toList();
    }

    @Transactional
    public TimeBlockView create(Instant startAt, Instant endAt, String reason, UUID calendarId) {
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw ApplicationException.badRequest("The end of a blocked time must be after its start.");
        }
        if (calendarId != null && !calendars.existsById(calendarId)) {
            throw ApplicationException.badRequest("Calendar not found.");
        }
        TimeBlockEntity entity = new TimeBlockEntity();
        entity.setStartAt(startAt);
        entity.setEndAt(endAt);
        entity.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        entity.setCalendarId(calendarId);
        return repository.save(entity).toView();
    }

    @Transactional
    public void delete(UUID id) {
        if (!repository.existsById(id)) {
            throw ApplicationException.notFound("Blocked time not found.");
        }
        repository.deleteById(id);
    }
}
