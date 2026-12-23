package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.scheduling.domain.StaffCommand;
import com.tigtech.misslaura.scheduling.domain.StaffView;
import com.tigtech.misslaura.scheduling.domain.WeeklyRange;
import com.tigtech.misslaura.scheduling.infrastructure.StaffHoursEntity;
import com.tigtech.misslaura.scheduling.infrastructure.StaffHoursRepository;
import com.tigtech.misslaura.scheduling.infrastructure.StaffMemberEntity;
import com.tigtech.misslaura.scheduling.infrastructure.StaffMemberRepository;
import com.tigtech.misslaura.scheduling.infrastructure.StaffServiceEntity;
import com.tigtech.misslaura.scheduling.infrastructure.StaffServiceRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The business's staff members: who they are, which services they do and when they work. With active staff members,
 * a business serves one client per free staff member at a time; without any, it works as one person.
 */
@Service
public class StaffService {

    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final int MAX_STAFF = 50;

    private final StaffMemberRepository members;
    private final StaffServiceRepository services;
    private final StaffHoursRepository hours;
    private final CatalogService catalog;
    private final Clock clock;

    public StaffService(StaffMemberRepository members, StaffServiceRepository services, StaffHoursRepository hours,
                        CatalogService catalog, Clock clock) {
        this.members = members;
        this.services = services;
        this.hours = hours;
        this.catalog = catalog;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<StaffView> list() {
        Map<UUID, Set<UUID>> serviceIds = services.findAllLinks().stream()
                .collect(Collectors.groupingBy(s -> s.getKey().staffId(), Collectors.mapping(s -> s.getKey().serviceId(), Collectors.toSet())));
        Map<UUID, List<WeeklyRange>> ranges = hours.findAllOrdered().stream()
                .collect(Collectors.groupingBy(StaffHoursEntity::getStaffId,
                        Collectors.mapping(h -> new WeeklyRange(DayOfWeek.of(h.getDayOfWeek()), h.getStartTime(), h.getEndTime()), Collectors.toList())));
        return members.findAllByOrderBySortOrderAscNameAsc().stream()
                .map(m -> new StaffView(m.getId(), m.getName(), m.getColor(), m.isActive(), m.getSortOrder(), m.isAllServices(),
                        m.isAllServices() ? Set.of() : serviceIds.getOrDefault(m.getId(), Set.of()), ranges.getOrDefault(m.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StaffView> active() {
        return list().stream().filter(StaffView::active).toList();
    }

    /** True when the business has staff members: then every booking goes to one of them. */
    @Transactional(readOnly = true)
    public boolean inUse() {
        return members.existsByActiveTrue();
    }

    @Transactional(readOnly = true)
    public Optional<StaffView> find(UUID id) {
        return id == null ? Optional.empty() : list().stream().filter(s -> s.id().equals(id)).findFirst();
    }

    /**
     * The active staff members who can take this service, in their order. {@code only}, when set, narrows it to that one
     * staff member (a flow fixed to them, or the client's choice).
     */
    @Transactional(readOnly = true)
    public List<StaffView> eligible(UUID serviceId, UUID only) {
        return active().stream().filter(s -> s.does(serviceId)).filter(s -> only == null || s.id().equals(only)).toList();
    }

    @Transactional
    public StaffView create(StaffCommand command) {
        if (members.count() >= MAX_STAFF) {
            throw ApplicationException.badRequest("A business can have up to " + MAX_STAFF + " staff members.");
        }
        StaffMemberEntity entity = new StaffMemberEntity(UUID.randomUUID(), clock.instant());
        return save(entity, command);
    }

    @Transactional
    public StaffView update(UUID id, StaffCommand command) {
        return save(members.findById(id).orElseThrow(() -> ApplicationException.notFound("Staff member not found.")), command);
    }

    /** Their appointments stay, without a staff member, so the owner can give them to someone else. */
    @Transactional
    public void delete(UUID id) {
        StaffMemberEntity entity = members.findById(id).orElseThrow(() -> ApplicationException.notFound("Staff member not found."));
        services.deleteByStaff(id);
        hours.deleteByStaff(id);
        members.delete(entity);
    }

    private StaffView save(StaffMemberEntity entity, StaffCommand command) {
        String name = command.name() == null ? "" : command.name().trim();
        if (name.isEmpty() || name.length() > 80) {
            throw ApplicationException.badRequest("Enter a name of up to 80 characters.");
        }
        if (command.color() == null || !COLOR.matcher(command.color()).matches()) {
            throw ApplicationException.badRequest("Choose a colour.");
        }
        Set<UUID> serviceIds = command.allServices() || command.serviceIds() == null ? Set.of() : Set.copyOf(command.serviceIds());
        if (!command.allServices() && serviceIds.isEmpty()) {
            throw ApplicationException.badRequest("Choose at least one service, or let them do every service.");
        }
        serviceIds.forEach(catalog::get);
        List<WeeklyRange> ranges = noOverlaps(command.hours() == null ? List.of() : command.hours());

        entity.setName(name);
        entity.setColor(command.color().toLowerCase());
        entity.setActive(command.active());
        entity.setSortOrder(command.sortOrder());
        entity.setAllServices(command.allServices());
        members.saveAndFlush(entity);

        services.deleteByStaff(entity.getId());
        services.saveAll(serviceIds.stream().map(s -> new StaffServiceEntity(entity.getId(), s)).toList());
        hours.deleteByStaff(entity.getId());
        for (WeeklyRange range : ranges) {
            StaffHoursEntity h = new StaffHoursEntity();
            h.setStaffId(entity.getId());
            h.setDayOfWeek((short) range.day().getValue());
            h.setStartTime(range.start());
            h.setEndTime(range.end());
            hours.save(h);
        }
        hours.flush();
        return find(entity.getId()).orElseThrow();
    }

    private static List<WeeklyRange> noOverlaps(List<WeeklyRange> ranges) {
        List<WeeklyRange> sorted = ranges.stream().sorted(Comparator.comparing(WeeklyRange::day).thenComparing(WeeklyRange::start)).toList();
        for (int i = 1; i < sorted.size(); i++) {
            WeeklyRange previous = sorted.get(i - 1);
            WeeklyRange current = sorted.get(i);
            if (previous.day() == current.day() && current.start().isBefore(previous.end())) {
                throw ApplicationException.badRequest("Working hours on the same day cannot overlap.");
            }
        }
        return sorted;
    }
}
