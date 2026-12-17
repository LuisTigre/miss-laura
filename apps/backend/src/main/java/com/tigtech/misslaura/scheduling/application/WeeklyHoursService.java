package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.scheduling.infrastructure.WeeklyHoursEntity;
import com.tigtech.misslaura.scheduling.infrastructure.WeeklyHoursRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The fixed recurring weekly base schedule of a staff member. Date-specific changes live in {@link AvailabilityExceptionService}. */
@Service
public class WeeklyHoursService {

    private final WeeklyHoursRepository repository;
    private final StaffService staff;

    public WeeklyHoursService(WeeklyHoursRepository repository, StaffService staff) {
        this.repository = repository;
        this.staff = staff;
    }

    /** The week of the default staff member. */
    @Transactional
    public List<WeeklyRange> week() {
        return week(null);
    }

    /** The week of {@code staffId}, or of the default staff member when it is null. */
    @Transactional
    public List<WeeklyRange> week(UUID staffId) {
        return repository.findByStaffIdOrderByDayOfWeekAscStartTimeAsc(staff.resolve(staffId)).stream()
                .map(e -> new WeeklyRange(DayOfWeek.of(e.getDayOfWeek()), e.getStartTime(), e.getEndTime()))
                .toList();
    }

    @Transactional
    public List<WeeklyRange> replaceWeek(List<WeeklyRange> ranges) {
        return replaceWeek(null, ranges);
    }

    /** Replaces the whole week. Several ranges per day are fine as long as they do not overlap. */
    @Transactional
    public List<WeeklyRange> replaceWeek(UUID staffId, List<WeeklyRange> ranges) {
        UUID resolved = staff.resolve(staffId);
        List<WeeklyRange> sorted = ranges.stream()
                .sorted(Comparator.comparing(WeeklyRange::day).thenComparing(WeeklyRange::start))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            WeeklyRange previous = sorted.get(i - 1);
            WeeklyRange current = sorted.get(i);
            if (previous.day() == current.day() && current.start().isBefore(previous.end())) {
                throw ApplicationException.badRequest("Working hours on the same day cannot overlap.");
            }
        }
        repository.deleteAllByStaffId(resolved);
        repository.saveAll(sorted.stream().map(range -> {
            WeeklyHoursEntity entity = new WeeklyHoursEntity();
            entity.setStaffId(resolved);
            entity.setDayOfWeek((short) range.day().getValue());
            entity.setStartTime(range.start());
            entity.setEndTime(range.end());
            return entity;
        }).toList());
        return sorted;
    }
}
