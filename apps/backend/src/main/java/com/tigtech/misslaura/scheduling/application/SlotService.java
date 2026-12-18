package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.scheduling.domain.SlotOverride;
import com.tigtech.misslaura.scheduling.domain.SlotOverrideView;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.scheduling.infrastructure.OpenWindowEntity;
import com.tigtech.misslaura.scheduling.infrastructure.OpenWindowRepository;
import com.tigtech.misslaura.scheduling.infrastructure.SlotOverrideEntity;
import com.tigtech.misslaura.scheduling.infrastructure.SlotOverrideRepository;
import com.tigtech.misslaura.scheduling.infrastructure.SlotTemplateEntity;
import com.tigtech.misslaura.scheduling.infrastructure.SlotTemplateRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.GroupDuplicated;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;

/** The fixed slots, open windows and date overrides of each client group. */
@Service
public class SlotService {

    private final SlotTemplateRepository templates;
    private final OpenWindowRepository windows;
    private final SlotOverrideRepository overrides;
    private final ClientGroupService groups;

    public SlotService(SlotTemplateRepository templates, OpenWindowRepository windows, SlotOverrideRepository overrides,
                       ClientGroupService groups) {
        this.templates = templates;
        this.windows = windows;
        this.overrides = overrides;
        this.groups = groups;
    }

    @Transactional(readOnly = true)
    public List<WeeklyRange> fixedSlots(UUID groupId) {
        return templates.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(groupId).stream()
                .map(t -> new WeeklyRange(DayOfWeek.of(t.getDayOfWeek()), t.getStartTime(), t.getEndTime())).toList();
    }

    /** Replaces the whole week of fixed slots. Exact duplicates are merged; slots on the same day must not overlap. */
    @Transactional
    public List<WeeklyRange> replaceFixedSlots(UUID groupId, List<WeeklyRange> slots) {
        groups.get(groupId);
        List<WeeklyRange> sorted = noOverlaps(slots.stream().distinct().toList(), "Time slots on the same day cannot overlap.");
        templates.deleteByGroup(groupId);
        for (WeeklyRange slot : sorted) {
            SlotTemplateEntity entity = new SlotTemplateEntity();
            entity.setGroupId(groupId);
            entity.setDayOfWeek((short) slot.day().getValue());
            entity.setStartTime(slot.start());
            entity.setEndTime(slot.end());
            templates.save(entity);
        }
        return fixedSlots(groupId);
    }

    @Transactional(readOnly = true)
    public List<WeeklyRange> openWindows(UUID groupId) {
        return windows.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(groupId).stream()
                .map(w -> new WeeklyRange(DayOfWeek.of(w.getDayOfWeek()), w.getStartTime(), w.getEndTime())).toList();
    }

    /** Replaces the whole week of open windows. Several windows per day are fine as long as they do not overlap. */
    @Transactional
    public List<WeeklyRange> replaceOpenWindows(UUID groupId, List<WeeklyRange> ranges) {
        groups.get(groupId);
        List<WeeklyRange> sorted = noOverlaps(ranges, "Open hours on the same day cannot overlap.");
        windows.deleteByGroup(groupId);
        for (WeeklyRange range : sorted) {
            OpenWindowEntity entity = new OpenWindowEntity();
            entity.setGroupId(groupId);
            entity.setDayOfWeek((short) range.day().getValue());
            entity.setStartTime(range.start());
            entity.setEndTime(range.end());
            windows.save(entity);
        }
        return openWindows(groupId);
    }

    /** The overrides that apply to a group in the range: its own and the all-groups ones, as the engine wants them. */
    @Transactional(readOnly = true)
    public List<SlotOverride> overridesFor(UUID groupId, LocalDate from, LocalDate to) {
        return overrides.findForGroup(from, to, groupId).stream()
                .map(o -> new SlotOverride(o.getDate(), o.getGroupId() == null, o.isClosed(), List.of(o.getStartTimes()))).toList();
    }

    /** Stored overrides in a range, for the owner's calendar of changes. A null group lists every override. */
    @Transactional(readOnly = true)
    public List<SlotOverrideView> listOverrides(LocalDate from, LocalDate to, UUID groupId) {
        List<SlotOverrideEntity> found = groupId == null ? overrides.findAllBetween(from, to) : overrides.findForGroup(from, to, groupId);
        return found.stream().map(SlotOverrideEntity::toView).toList();
    }

    /** Closes a date, or replaces its fixed slots, for one group or (groupId null) for all of them. One override per date and group. */
    @Transactional
    public SlotOverrideView upsertOverride(LocalDate date, UUID groupId, boolean closed, List<LocalTime> startTimes) {
        if (date == null) {
            throw ApplicationException.badRequest("Choose a date.");
        }
        if (groupId != null) {
            groups.get(groupId);
        }
        List<LocalTime> times = startTimes == null ? List.of() : new TreeSet<>(startTimes).stream().toList();
        if (!closed && times.isEmpty()) {
            throw ApplicationException.badRequest("Add at least one start time, or close the day.");
        }
        SlotOverrideEntity entity = (groupId == null ? overrides.findAllGroupsOn(date) : overrides.findByDateAndGroupId(date, groupId))
                .orElseGet(SlotOverrideEntity::new);
        entity.setDate(date);
        entity.setGroupId(groupId);
        entity.setClosed(closed);
        entity.setStartTimes(closed ? new LocalTime[0] : times.toArray(new LocalTime[0]));
        return overrides.save(entity).toView();
    }

    @Transactional
    public void deleteOverride(UUID id) {
        if (!overrides.existsById(id)) {
            throw ApplicationException.notFound("Override not found.");
        }
        overrides.deleteById(id);
    }

    /** A duplicated group gets the same fixed slots and open windows (date overrides are one-offs and stay behind). */
    @EventListener
    void onGroupDuplicated(GroupDuplicated event) {
        for (SlotTemplateEntity t : templates.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(event.sourceGroupId())) {
            SlotTemplateEntity copy = new SlotTemplateEntity();
            copy.setGroupId(event.newGroupId());
            copy.setDayOfWeek(t.getDayOfWeek());
            copy.setStartTime(t.getStartTime());
            templates.save(copy);
        }
        for (OpenWindowEntity w : windows.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(event.sourceGroupId())) {
            OpenWindowEntity copy = new OpenWindowEntity();
            copy.setGroupId(event.newGroupId());
            copy.setDayOfWeek(w.getDayOfWeek());
            copy.setStartTime(w.getStartTime());
            copy.setEndTime(w.getEndTime());
            windows.save(copy);
        }
    }

    private static List<WeeklyRange> noOverlaps(List<WeeklyRange> ranges, String message) {
        List<WeeklyRange> sorted = ranges.stream().sorted(Comparator.comparing(WeeklyRange::day).thenComparing(WeeklyRange::start)).toList();
        for (int i = 1; i < sorted.size(); i++) {
            WeeklyRange previous = sorted.get(i - 1);
            WeeklyRange current = sorted.get(i);
            if (previous.day() == current.day() && current.start().isBefore(previous.end())) {
                throw ApplicationException.badRequest(message);
            }
        }
        return sorted;
    }
}
