package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.scheduling.domain.DefaultSlot;
import com.tigtech.misslaura.scheduling.domain.SlotEdit;
import com.tigtech.misslaura.scheduling.domain.SlotRuleEdit;
import com.tigtech.misslaura.scheduling.infrastructure.GroupSlotRuleEntity;
import com.tigtech.misslaura.scheduling.infrastructure.GroupSlotRuleRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;

/** The fixed slots (the Default group's, and each other group's restrictions on them), open windows and date overrides. */
@Service
public class SlotService {

    private final SlotTemplateRepository templates;
    private final OpenWindowRepository windows;
    private final SlotOverrideRepository overrides;
    private final ClientGroupService groups;
    private final GroupSlotRuleRepository rules;

    public SlotService(SlotTemplateRepository templates, OpenWindowRepository windows, SlotOverrideRepository overrides,
                       ClientGroupService groups, GroupSlotRuleRepository rules) {
        this.rules = rules;
        this.templates = templates;
        this.windows = windows;
        this.overrides = overrides;
        this.groups = groups;
    }

    /**
     * The fixed slots a group offers: the Default group's own slots, or for any other group the Default slots as its
     * restrictions leave them (a slot turned off is gone, a shortened one keeps only its shorter range).
     */
    @Transactional(readOnly = true)
    public List<WeeklyRange> fixedSlots(UUID groupId) {
        return slotsWithIds(groupId).stream().map(SlotEdit::range).toList();
    }

    /** As {@link #fixedSlots}, each with the id of the Default slot it comes from. */
    @Transactional(readOnly = true)
    public List<SlotEdit> slotsWithIds(UUID groupId) {
        ClientGroupView group = groups.get(groupId);
        if (group.defaultGroup() || groups.defaultGroup().isEmpty()) {
            return templates.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(groupId).stream().map(SlotService::edit).toList();
        }
        return defaultSlots(groupId).stream()
                .flatMap(s -> s.offered().map(range -> new SlotEdit(s.slotId(), range)).stream()).toList();
    }

    /** Every Default slot, with what this group offers of it. For the Default group itself, every slot is whole. */
    @Transactional(readOnly = true)
    public List<DefaultSlot> defaultSlots(UUID groupId) {
        ClientGroupView group = groups.get(groupId);
        ClientGroupView base = groups.defaultGroup().orElse(group);
        Map<UUID, GroupSlotRuleEntity> bySlot = group.defaultGroup() ? Map.of()
                : rules.findByGroupId(groupId).stream().collect(Collectors.toMap(GroupSlotRuleEntity::getSlotId, r -> r, (a, b) -> b));
        List<DefaultSlot> result = new ArrayList<>();
        for (SlotTemplateEntity t : templates.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(base.id())) {
            WeeklyRange range = edit(t).range();
            GroupSlotRuleEntity rule = bySlot.get(t.getId());
            if (rule == null) {
                result.add(new DefaultSlot(t.getId(), range, true, range.start(), range.end()));
            } else if (!rule.isEnabled()) {
                result.add(new DefaultSlot(t.getId(), range, false, range.start(), range.end()));
            } else {
                // A Default slot made shorter later cuts the group's range with it.
                LocalTime start = latest(rule.getStartTime(), range.start());
                LocalTime end = earliest(rule.getEndTime(), range.end());
                result.add(end.isAfter(start) ? new DefaultSlot(t.getId(), range, true, start, end)
                        : new DefaultSlot(t.getId(), range, false, range.start(), range.end()));
            }
        }
        return result;
    }

    /**
     * Saves the Default group's slots: a slot with an id is changed in place (the groups' restrictions on it stay), one
     * without is added, and a slot left out is removed with every restriction on it. Slots on one day must not overlap.
     */
    @Transactional
    public List<SlotEdit> replaceFixedSlots(UUID groupId, List<SlotEdit> slots) {
        ClientGroupView group = groups.get(groupId);
        if (!group.defaultGroup()) {
            throw ApplicationException.badRequest(
                    "Time slots are set on the Default group. This group follows them: turn its slots off or shorten them instead.");
        }
        Map<WeeklyRange, SlotEdit> unique = new LinkedHashMap<>();
        for (SlotEdit slot : slots) {
            unique.putIfAbsent(slot.range(), slot);
        }
        noOverlaps(List.copyOf(unique.keySet()), "Time slots on the same day cannot overlap.");
        Map<UUID, SlotTemplateEntity> existing = templates.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(groupId).stream()
                .collect(Collectors.toMap(SlotTemplateEntity::getId, t -> t));
        Set<UUID> kept = new HashSet<>();
        for (SlotEdit slot : unique.values()) {
            if (slot.id() != null && existing.containsKey(slot.id())) {
                kept.add(slot.id());
            }
        }
        List<UUID> removed = existing.keySet().stream().filter(id -> !kept.contains(id)).toList();
        if (!removed.isEmpty()) {
            rules.deleteBySlots(removed);
            templates.deleteAllByIdInBatch(removed);
        }
        Set<UUID> updated = new HashSet<>();
        for (SlotEdit slot : unique.values()) {
            SlotTemplateEntity entity = slot.id() != null && kept.contains(slot.id()) && updated.add(slot.id())
                    ? templates.findById(slot.id()).orElseThrow() : new SlotTemplateEntity();
            entity.setGroupId(groupId);
            entity.setDayOfWeek((short) slot.range().day().getValue());
            entity.setStartTime(slot.range().start());
            entity.setEndTime(slot.range().end());
            templates.save(entity);
        }
        templates.flush();
        return slotsWithIds(groupId);
    }

    /**
     * Saves which Default slots a group offers, and for each one on, the range inside it. A slot not sent keeps the
     * whole Default slot. The Default group itself has no restrictions.
     */
    @Transactional
    public List<DefaultSlot> replaceSlotRules(UUID groupId, List<SlotRuleEdit> edits) {
        ClientGroupView group = groups.get(groupId);
        if (group.defaultGroup()) {
            throw ApplicationException.badRequest("The Default group has no restrictions: change its time slots instead.");
        }
        ClientGroupView base = groups.defaultGroup().orElseThrow(() -> ApplicationException.badRequest("Create the Default group first."));
        Map<UUID, WeeklyRange> baseSlots = templates.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(base.id()).stream()
                .collect(Collectors.toMap(SlotTemplateEntity::getId, t -> edit(t).range()));
        Map<UUID, GroupSlotRuleEntity> wanted = new LinkedHashMap<>();
        for (SlotRuleEdit e : edits) {
            WeeklyRange range = baseSlots.get(e.slotId());
            if (range == null) {
                throw ApplicationException.badRequest("A Default time slot has changed meanwhile. Reload the page and try again.");
            }
            GroupSlotRuleEntity rule = new GroupSlotRuleEntity();
            rule.setGroupId(groupId);
            rule.setSlotId(e.slotId());
            rule.setEnabled(e.enabled());
            if (e.enabled()) {
                LocalTime start = e.start() == null ? range.start() : e.start();
                LocalTime end = e.end() == null ? range.end() : e.end();
                if (!end.isAfter(start)) {
                    throw ApplicationException.badRequest("Each time slot must end after it starts.");
                }
                if (start.isBefore(range.start()) || end.isAfter(range.end())) {
                    throw ApplicationException.badRequest("A group's time slot must stay inside the Default slot (%s – %s)."
                            .formatted(range.start(), range.end()));
                }
                if (start.equals(range.start()) && end.equals(range.end())) {
                    wanted.remove(e.slotId());
                    continue;
                }
                rule.setStartTime(start);
                rule.setEndTime(end);
            }
            wanted.put(e.slotId(), rule);
        }
        rules.deleteByGroup(groupId);
        rules.saveAll(wanted.values());
        rules.flush();
        return defaultSlots(groupId);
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

    /** A duplicated group gets the same restrictions on the Default slots and the same open windows (date overrides are one-offs and stay behind). */
    @EventListener
    void onGroupDuplicated(GroupDuplicated event) {
        for (GroupSlotRuleEntity r : rules.findByGroupId(event.sourceGroupId())) {
            GroupSlotRuleEntity copy = new GroupSlotRuleEntity();
            copy.setGroupId(event.newGroupId());
            copy.setSlotId(r.getSlotId());
            copy.setEnabled(r.isEnabled());
            copy.setStartTime(r.getStartTime());
            copy.setEndTime(r.getEndTime());
            rules.save(copy);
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

    private static SlotEdit edit(SlotTemplateEntity t) {
        return new SlotEdit(t.getId(), new WeeklyRange(DayOfWeek.of(t.getDayOfWeek()), t.getStartTime(), t.getEndTime()));
    }

    private static LocalTime latest(LocalTime a, LocalTime b) {
        return a == null ? b : a.isAfter(b) ? a : b;
    }

    private static LocalTime earliest(LocalTime a, LocalTime b) {
        return a == null ? b : a.isBefore(b) ? a : b;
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
