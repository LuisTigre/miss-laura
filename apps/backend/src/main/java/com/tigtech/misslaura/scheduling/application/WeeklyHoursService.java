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

@Service
public class WeeklyHoursService {

    private final WeeklyHoursRepository repository;

    public WeeklyHoursService(WeeklyHoursRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<WeeklyRange> week() {
        return repository.findAllByOrderByDayOfWeekAscStartTimeAsc().stream()
                .map(e -> new WeeklyRange(DayOfWeek.of(e.getDayOfWeek()), e.getStartTime(), e.getEndTime()))
                .toList();
    }

    /** Replaces the whole week. Several ranges per day are fine as long as they do not overlap. */
    @Transactional
    public List<WeeklyRange> replaceWeek(List<WeeklyRange> ranges) {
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
        repository.deleteAllInBatch();
        repository.saveAll(sorted.stream().map(range -> {
            WeeklyHoursEntity entity = new WeeklyHoursEntity();
            entity.setDayOfWeek((short) range.day().getValue());
            entity.setStartTime(range.start());
            entity.setEndTime(range.end());
            return entity;
        }).toList());
        return sorted;
    }
}
