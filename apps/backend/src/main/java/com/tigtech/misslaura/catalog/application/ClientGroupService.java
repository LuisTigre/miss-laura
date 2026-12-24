package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.StaffRule;
import com.tigtech.misslaura.catalog.domain.CalendarDirectory;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.GroupServiceView;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.PriceResolution;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.catalog.domain.SurveyDirectory;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkRepository;
import com.tigtech.misslaura.catalog.infrastructure.ClientGroupEntity;
import com.tigtech.misslaura.catalog.infrastructure.ClientGroupRepository;
import com.tigtech.misslaura.catalog.infrastructure.GroupServiceEntity;
import com.tigtech.misslaura.catalog.infrastructure.GroupServiceId;
import com.tigtech.misslaura.catalog.infrastructure.GroupServiceRepository;
import com.tigtech.misslaura.catalog.infrastructure.ServiceEntity;
import com.tigtech.misslaura.catalog.infrastructure.ServiceRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.GroupCalendarChanged;
import com.tigtech.misslaura.shared.events.GroupDuplicated;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Client groups: who is served, by which calendar, with which services, prices and rules. Groups are data. */
@Service
public class ClientGroupService {

    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private final ClientGroupRepository groups;
    private final GroupServiceRepository groupServices;
    private final ServiceRepository services;
    private final CalendarDirectory calendars;
    private final RulesResolver rules;
    private final ApplicationEventPublisher events;
    private final SurveyDirectory surveys;
    private final BookingLinkRepository links;

    public ClientGroupService(ClientGroupRepository groups, GroupServiceRepository groupServices, ServiceRepository services,
                              CalendarDirectory calendars, RulesResolver rules, ApplicationEventPublisher events, SurveyDirectory surveys,
                              BookingLinkRepository links) {
        this.surveys = surveys;
        this.links = links;
        this.groups = groups;
        this.groupServices = groupServices;
        this.services = services;
        this.calendars = calendars;
        this.rules = rules;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ClientGroupView> list() {
        return groups.findAllByOrderBySortOrderAscNameAsc().stream().map(ClientGroupEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ClientGroupView> find(UUID id) {
        return id == null ? Optional.empty() : groups.findById(id).map(ClientGroupEntity::toView);
    }

    @Transactional(readOnly = true)
    public ClientGroupView get(UUID id) {
        return find(id).orElseThrow(() -> ApplicationException.notFound("Group not found."));
    }

    /** The group whose time slots every other group follows, if there is any group yet. */
    @Transactional(readOnly = true)
    public Optional<ClientGroupView> defaultGroup() {
        return groups.findFirstByDefaultGroupTrue().map(ClientGroupEntity::toView);
    }

    @Transactional(readOnly = true)
    public List<ClientGroupView> onCalendar(UUID calendarId) {
        return groups.findByCalendarId(calendarId).stream().map(ClientGroupEntity::toView).toList();
    }

    /** The group an owner booking goes to when none is chosen: the first active group that offers the service. */
    @Transactional(readOnly = true)
    public Optional<ClientGroupView> defaultGroupFor(UUID serviceId) {
        List<ClientGroupEntity> all = groups.findAllByOrderBySortOrderAscNameAsc().stream().filter(ClientGroupEntity::isActive).toList();
        if (serviceId != null) {
            Set<UUID> offering = groupServices.findByService(serviceId).stream().map(g -> g.getId().groupId()).collect(Collectors.toSet());
            Optional<ClientGroupEntity> match = all.stream().filter(g -> offering.contains(g.getId())).findFirst();
            if (match.isPresent()) {
                return match.map(ClientGroupEntity::toView);
            }
        }
        return all.stream().findFirst().map(ClientGroupEntity::toView);
    }

    @Transactional
    public ClientGroupView create(GroupCommand command) {
        ClientGroupEntity entity = new ClientGroupEntity();
        apply(entity, command, null);
        entity.setSortOrder(groups.maxSortOrder() + 1);
        entity.setDefaultGroup(groups.findFirstByDefaultGroupTrue().isEmpty());
        return groups.save(entity).toView();
    }

    @Transactional
    public ClientGroupView update(UUID id, GroupCommand command) {
        ClientGroupEntity entity = groups.findById(id).orElseThrow(() -> ApplicationException.notFound("Group not found."));
        UUID previousCalendar = entity.getCalendarId();
        apply(entity, command, id);
        if (!entity.getCalendarId().equals(previousCalendar)) {
            events.publishEvent(new GroupCalendarChanged(id, previousCalendar, entity.getCalendarId()));
        }
        return groups.save(entity).toView();
    }

    /** How the group picks the staff member (null choice: automatic). */
    @Transactional(readOnly = true)
    public StaffRule staffRule(UUID groupId) {
        return groups.findById(groupId).orElseThrow(() -> ApplicationException.notFound("Group not found.")).staffRule();
    }

    /** The staff member of a FIXED rule is checked by the caller, which knows the staff. */
    @Transactional
    public StaffRule setStaffRule(UUID groupId, StaffRule rule) {
        ClientGroupEntity group = groups.findById(groupId).orElseThrow(() -> ApplicationException.notFound("Group not found."));
        group.applyStaffRule(rule);
        return groups.save(group).staffRule();
    }

    /** A copy with the same rules and services; the other modules copy their own per-group data. */
    @Transactional
    public ClientGroupView duplicate(UUID id) {
        ClientGroupEntity source = groups.findById(id).orElseThrow(() -> ApplicationException.notFound("Group not found."));
        ClientGroupEntity copy = new ClientGroupEntity();
        copy.setName(source.getName() + " (copy)");
        copy.setSlug(freeSlug(source.getSlug() + "-copy"));
        copy.setColor(source.getColor());
        copy.setDescription(source.getDescription());
        copy.setPriority(source.getPriority());
        copy.setActive(source.isActive());
        copy.setCalendarId(source.getCalendarId());
        copy.setDisplayStyle(source.getDisplayStyle());
        copy.applyStaffRule(source.staffRule());
        copy.getRules().apply(source.getRules().toRuleSet());
        copy.setSortOrder(groups.maxSortOrder() + 1);
        ClientGroupEntity saved = groups.save(copy);
        for (GroupServiceEntity row : groupServices.findByGroup(id)) {
            GroupServiceEntity copied = new GroupServiceEntity(new GroupServiceId(saved.getId(), row.getId().serviceId()));
            copied.setPriceCents(row.getPriceCents());
            copied.setDepositCents(row.getDepositCents());
            copied.setSortOrder(row.getSortOrder());
            groupServices.save(copied);
        }
        events.publishEvent(new GroupDuplicated(id, saved.getId()));
        return saved.toView();
    }

    /**
     * Deletes a group with its booking links (personal links included), services, time slots and loyalty terms.
     * Appointments already booked stay, without the group; its clients and segments are left without a group. The Default
     * group cannot go: every other group's time slots come from it.
     */
    @Transactional
    public void delete(UUID id) {
        ClientGroupEntity entity = groups.findById(id).orElseThrow(() -> ApplicationException.notFound("Group not found."));
        if (entity.isDefaultGroup()) {
            throw ApplicationException.conflict("The Default group cannot be deleted: every other group's time slots come from it.");
        }
        links.deleteAll(links.findByGroupIdOrderBySortOrderAscNameAsc(id));
        links.flush();
        groups.delete(entity);
        groups.flush();
    }

    @Transactional(readOnly = true)
    public List<GroupServiceView> servicesOf(UUID groupId) {
        return groupServices.findByGroup(groupId).stream().map(GroupServiceEntity::toView).toList();
    }

    /** The groups that offer a service, with the price each charges (for the catalog screen). */
    @Transactional(readOnly = true)
    public List<GroupServiceView> offeringsOf(UUID serviceId) {
        return groupServices.findByService(serviceId).stream().map(GroupServiceEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public Map<UUID, List<GroupServiceView>> offeringsByService() {
        return groupServices.findAll().stream().map(GroupServiceEntity::toView)
                .collect(Collectors.groupingBy(GroupServiceView::serviceId));
    }

    /** Replaces the whole list of services of a group. */
    @Transactional
    public List<GroupServiceView> replaceServices(UUID groupId, List<GroupServiceCommand> commands) {
        ClientGroupEntity group = groups.findById(groupId).orElseThrow(() -> ApplicationException.notFound("Group not found."));
        Set<UUID> seen = new HashSet<>();
        for (GroupServiceCommand command : commands) {
            if (command.serviceId() == null || !services.existsById(command.serviceId())) {
                throw ApplicationException.badRequest("Service not found.");
            }
            if (!seen.add(command.serviceId())) {
                throw ApplicationException.badRequest("A service can only be listed once.");
            }
            if ((command.priceCents() != null && command.priceCents() < 0) || (command.depositCents() != null && command.depositCents() < 0)) {
                throw ApplicationException.badRequest("Prices cannot be negative.");
            }
        }
        RuleSet own = group.getRules().toRuleSet();
        if (own.serviceSelection() == ServiceSelection.PRESET && own.defaultServiceId() != null && !seen.contains(own.defaultServiceId())) {
            throw ApplicationException.badRequest("The default service of this group must stay in its list.");
        }
        groupServices.deleteByGroup(groupId);
        int order = 0;
        for (GroupServiceCommand command : commands) {
            GroupServiceEntity row = new GroupServiceEntity(new GroupServiceId(groupId, command.serviceId()));
            row.setPriceCents(command.priceCents());
            row.setDepositCents(command.depositCents());
            row.setSortOrder(order++);
            groupServices.save(row);
        }
        return servicesOf(groupId);
    }

    /** The active services of a group with the group's prices (null overrides fall back to the catalog). */
    @Transactional(readOnly = true)
    public List<OfferedService> offered(UUID groupId) {
        List<OfferedService> result = new ArrayList<>();
        for (GroupServiceEntity row : groupServices.findByGroup(groupId)) {
            ServiceEntity service = services.findById(row.getId().serviceId()).orElse(null);
            if (service == null || !service.isActive()) {
                continue;
            }
            ServiceView view = service.toView();
            int price = PriceResolution.effectivePrice(view.priceCents(), row.getPriceCents(), null);
            int deposit = row.getDepositCents() != null ? row.getDepositCents() : view.depositCents();
            result.add(new OfferedService(view, price, Math.min(deposit, price)));
        }
        return result;
    }

    private void apply(ClientGroupEntity entity, GroupCommand command, UUID existingId) {
        String name = command.name() == null ? "" : command.name().trim();
        if (name.isEmpty()) {
            throw ApplicationException.badRequest("Group name is required.");
        }
        String color = command.color() == null || command.color().isBlank() ? "#c2410c" : command.color().trim();
        if (!COLOR.matcher(color).matches()) {
            throw ApplicationException.badRequest("Color must look like #c2410c.");
        }
        String slug = command.slug() == null || command.slug().isBlank() ? CatalogService.slugify(name) : command.slug().trim();
        if (!SLUG.matcher(slug).matches()) {
            throw ApplicationException.badRequest("Slug can only contain lowercase letters, digits and hyphens.");
        }
        boolean taken = existingId == null ? groups.existsBySlug(slug) : groups.existsBySlugAndIdNot(slug, existingId);
        if (taken) {
            if (command.slug() == null || command.slug().isBlank()) {
                slug = freeSlug(slug);
            } else {
                throw ApplicationException.conflict("Another group already uses this name in its link.");
            }
        }
        UUID calendarId = command.calendarId() != null ? command.calendarId() : calendars.defaultCalendarId();
        if (calendarId == null || !calendars.exists(calendarId)) {
            throw ApplicationException.badRequest("Calendar not found.");
        }
        RuleSet ruleSet = command.rules() == null ? RuleSet.EMPTY : command.rules();
        RuleValidation.validate(ruleSet, surveys);
        validateSelection(existingId, ruleSet);

        entity.setName(name);
        entity.setSlug(slug);
        entity.setColor(color);
        entity.setDescription(command.description() == null || command.description().isBlank() ? null : command.description().trim());
        entity.setPriority(command.priority());
        entity.setActive(command.active());
        entity.setCalendarId(calendarId);
        entity.getRules().apply(ruleSet);
        if (command.displayStyle() != null) {
            entity.setDisplayStyle(command.displayStyle());
        }
    }

    /** "Always book this service" needs a default service the group offers; "time only" needs nothing more. */
    private void validateSelection(UUID groupId, RuleSet ruleSet) {
        if (ruleSet.serviceSelection() != ServiceSelection.PRESET) {
            return;
        }
        UUID service = EffectiveBookingRules.resolve(rules.businessRules(), ruleSet, null, null).defaultServiceId();
        if (service == null) {
            throw ApplicationException.badRequest("Choose the service that this group always books.");
        }
        boolean offered = groupId != null && groupServices.findByGroup(groupId).stream().anyMatch(g -> g.getId().serviceId().equals(service));
        if (!offered) {
            throw ApplicationException.badRequest("The default service must be one the group offers. Add it to the group's services first.");
        }
    }

    private String freeSlug(String base) {
        String candidate = base;
        for (int i = 2; groups.existsBySlug(candidate); i++) {
            candidate = base + "-" + i;
        }
        return candidate;
    }
}
