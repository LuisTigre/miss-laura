package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.CalendarDirectory;
import com.tigtech.misslaura.scheduling.domain.CalendarView;
import com.tigtech.misslaura.scheduling.infrastructure.CalendarEntity;
import com.tigtech.misslaura.scheduling.infrastructure.CalendarRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Calendars: a person or team that takes one appointment at a time. Groups pointing at the same calendar share one
 * agenda; moving a group to another calendar makes them independent, with no code change.
 */
@Service
public class CalendarService implements CalendarDirectory {

    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");

    private final CalendarRepository calendars;
    private final ClientGroupService groups;

    public CalendarService(CalendarRepository calendars, @Lazy ClientGroupService groups) {
        this.calendars = calendars;
        this.groups = groups;
    }

    @Transactional(readOnly = true)
    public List<CalendarView> list() {
        return calendars.findAllByOrderBySortOrderAscNameAsc().stream().map(CalendarEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public Optional<CalendarView> find(UUID id) {
        return id == null ? Optional.empty() : calendars.findById(id).map(CalendarEntity::toView);
    }

    @Transactional(readOnly = true)
    public CalendarView get(UUID id) {
        return find(id).orElseThrow(() -> ApplicationException.notFound("Calendar not found."));
    }

    @Transactional
    public CalendarView create(String name, String color) {
        CalendarEntity entity = new CalendarEntity();
        apply(entity, name, color, true);
        entity.setSortOrder(calendars.maxSortOrder() + 1);
        return calendars.save(entity).toView();
    }

    @Transactional
    public CalendarView update(UUID id, String name, String color, boolean active) {
        CalendarEntity entity = calendars.findById(id).orElseThrow(() -> ApplicationException.notFound("Calendar not found."));
        if (!active && entity.isActive()) {
            if (calendars.findByActiveTrueOrderBySortOrderAscNameAsc().size() <= 1) {
                throw ApplicationException.conflict("At least one calendar must stay active.");
            }
            if (groups.onCalendar(id).stream().anyMatch(g -> g.active())) {
                throw ApplicationException.conflict("Move the groups served by this calendar to another one before archiving it.");
            }
        }
        apply(entity, name, color, active);
        return calendars.save(entity).toView();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(UUID calendarId) {
        return calendarId != null && calendars.existsById(calendarId);
    }

    @Override
    @Transactional(readOnly = true)
    public UUID defaultCalendarId() {
        return calendars.findByActiveTrueOrderBySortOrderAscNameAsc().stream().findFirst().map(CalendarEntity::getId).orElse(null);
    }

    private void apply(CalendarEntity entity, String name, String color, boolean active) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw ApplicationException.badRequest("Calendar name is required.");
        }
        String c = color == null || color.isBlank() ? "#c2410c" : color.trim();
        if (!COLOR.matcher(c).matches()) {
            throw ApplicationException.badRequest("Color must look like #c2410c.");
        }
        entity.setName(trimmed);
        entity.setColor(c);
        entity.setActive(active);
    }
}
