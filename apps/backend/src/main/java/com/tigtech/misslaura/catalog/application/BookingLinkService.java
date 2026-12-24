package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.StaffRule;
import com.tigtech.misslaura.catalog.domain.BookingLinkContext;
import com.tigtech.misslaura.catalog.domain.BookingLinkView;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.EffectiveBookingRules;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.catalog.domain.RuleSet;
import com.tigtech.misslaura.catalog.domain.SurveyDirectory;
import com.tigtech.misslaura.catalog.domain.ServiceSelection;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkEntity;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkRepository;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkStartTimesEntity;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkStartTimesId;
import com.tigtech.misslaura.catalog.infrastructure.BookingLinkStartTimesRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Booking links: what she shares. Every public use of a link goes through {@link #resolveUsable}, which refuses a link
 * that is inactive, revoked, expired or used up, always with the same answer so nobody learns which reason applies.
 */
@Service
public class BookingLinkService {

    /** The same message for every reason a link cannot be used. */
    public static final String LINK_GONE = "This booking link is no longer active. Please contact the business.";

    private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
    private static final String SUFFIX_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int SUFFIX_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BookingLinkRepository links;
    private final BookingLinkStartTimesRepository startTimes;
    private final ClientGroupService groups;
    private final RulesResolver rules;
    private final SurveyDirectory surveys;
    private final Clock clock;

    public BookingLinkService(BookingLinkRepository links, BookingLinkStartTimesRepository startTimes,
                              ClientGroupService groups, RulesResolver rules, SurveyDirectory surveys, Clock clock) {
        this.surveys = surveys;
        this.links = links;
        this.startTimes = startTimes;
        this.groups = groups;
        this.rules = rules;
        this.clock = clock;
    }

    // ---- reading -------------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<BookingLinkView> list(UUID groupId, boolean includeInactive) {
        Instant now = clock.instant();
        List<BookingLinkEntity> all = groupId == null ? links.findAllByOrderBySortOrderAscNameAsc()
                : links.findByGroupIdOrderBySortOrderAscNameAsc(groupId);
        return all.stream().map(BookingLinkEntity::toView)
                .filter(link -> includeInactive || link.access().isUsable(now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookingLinkView> listForClient(UUID clientId) {
        return links.findByClientIdOrderByCreatedAtDesc(clientId).stream().map(BookingLinkEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public BookingLinkView get(UUID id) {
        return find(id).orElseThrow(() -> ApplicationException.notFound("Link not found."));
    }

    @Transactional(readOnly = true)
    public Optional<BookingLinkView> find(UUID id) {
        return id == null ? Optional.empty() : links.findById(id).map(BookingLinkEntity::toView);
    }

    /** The links on the public index: listed, usable, of an active group, and not personal. */
    @Transactional(readOnly = true)
    public List<BookingLinkView> listPublic() {
        Instant now = clock.instant();
        return links.findAllByOrderBySortOrderAscNameAsc().stream().map(BookingLinkEntity::toView)
                .filter(link -> link.listed() && !link.isPersonal() && link.access().isUsable(now))
                .filter(link -> groups.find(link.groupId()).map(ClientGroupView::active).orElse(false))
                .toList();
    }

    /** The link, its group and the services it offers, or 404 with the one message used for every inactive link. */
    @Transactional(readOnly = true)
    public BookingLinkContext resolveUsable(String slug) {
        BookingLinkView link = slug == null ? null : links.findBySlug(slug).map(BookingLinkEntity::toView).orElse(null);
        if (link == null || !link.access().isUsable(clock.instant())) {
            throw ApplicationException.notFound(LINK_GONE);
        }
        ClientGroupView group = groups.find(link.groupId()).filter(ClientGroupView::active)
                .orElseThrow(() -> ApplicationException.notFound(LINK_GONE));
        return new BookingLinkContext(link, group, offered(group, link));
    }

    /** The context of a link whatever its state, for appointments already booked through it. */
    @Transactional(readOnly = true)
    public Optional<BookingLinkContext> contextOf(UUID linkId) {
        return find(linkId).flatMap(link -> groups.find(link.groupId()).map(group -> new BookingLinkContext(link, group, offered(group, link))));
    }

    /** The services a link offers: the active services of its group, narrowed by the link's own list when it has one. */
    @Transactional(readOnly = true)
    public List<OfferedService> offered(ClientGroupView group, BookingLinkView link) {
        List<OfferedService> all = groups.offered(group.id());
        if (link == null || link.serviceIds().isEmpty()) {
            return all;
        }
        return all.stream().filter(o -> link.serviceIds().contains(o.service().id())).toList();
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<LocalTime>> startTimesOf(UUID linkId) {
        Map<LocalDate, List<LocalTime>> result = new TreeMap<>();
        for (BookingLinkStartTimesEntity row : startTimes.findByLink(linkId)) {
            result.put(row.getId().date(), Arrays.asList(row.getStartTimes()));
        }
        return result;
    }

    // ---- editing -------------------------------------------------------------------------------------------

    @Transactional
    public BookingLinkView create(LinkCommand command) {
        ClientGroupView group = groups.get(command.groupId());
        BookingLinkEntity entity = new BookingLinkEntity();
        entity.setGroupId(group.id());
        String readable = readablePart(command.slug(), command.name());
        String suffix = newSuffix();
        entity.setSlug(freeSlug(readable + "-" + suffix));
        entity.setSlugSuffix(suffix);
        applyFields(entity, group, command);
        entity.setSortOrder(links.maxSortOrder() + 1);
        return links.save(entity).toView();
    }

    @Transactional
    public BookingLinkView update(UUID id, LinkCommand command) {
        BookingLinkEntity entity = links.findById(id).orElseThrow(() -> ApplicationException.notFound("Link not found."));
        ClientGroupView group = groups.get(entity.getGroupId());
        String readable = readablePart(command.slug(), command.name());
        String slug = entity.getSlugSuffix() == null ? readable : readable + "-" + entity.getSlugSuffix();
        if (!slug.equals(entity.getSlug())) {
            if (links.existsBySlugAndIdNot(slug, id)) {
                throw ApplicationException.conflict("Another link already uses this name in its address.");
            }
            entity.setSlug(slug);
        }
        applyFields(entity, group, command);
        return links.save(entity).toView();
    }

    /** From now on the link stops working for everyone who has it. Appointments already booked are not touched. */
    @Transactional
    public BookingLinkView revoke(UUID id) {
        BookingLinkEntity entity = links.findById(id).orElseThrow(() -> ApplicationException.notFound("Link not found."));
        if (entity.getRevokedAt() == null) {
            entity.setRevokedAt(clock.instant());
        }
        return links.save(entity).toView();
    }

    /** The link's own staff setting (null choice: it follows its group). */
    @Transactional(readOnly = true)
    public StaffRule staffRule(UUID linkId) {
        return links.findById(linkId).orElseThrow(() -> ApplicationException.notFound("Link not found.")).staffRule();
    }

    @Transactional
    public StaffRule setStaffRule(UUID linkId, StaffRule rule) {
        BookingLinkEntity link = links.findById(linkId).orElseThrow(() -> ApplicationException.notFound("Link not found."));
        link.applyStaffRule(rule);
        return links.save(link).staffRule();
    }

    /** A new link with the same group, services and rule overrides; the old one is revoked and points at the new one. */
    @Transactional
    public BookingLinkView regenerate(UUID id) {
        BookingLinkEntity old = links.findById(id).orElseThrow(() -> ApplicationException.notFound("Link not found."));
        BookingLinkEntity copy = new BookingLinkEntity();
        copy.setGroupId(old.getGroupId());
        copy.setName(old.getName());
        copy.setDescription(old.getDescription());
        copy.setListed(old.isListed());
        copy.setActive(true);
        copy.getRules().apply(old.getRules().toRuleSet());
        copy.applyStaffRule(old.staffRule());
        copy.setServiceIds(new HashSet<>(old.getServiceIds()));
        copy.setExpiresAt(old.getExpiresAt());
        copy.setMaxBookings(old.getMaxBookings());
        copy.setClientId(old.getClientId());
        copy.setNote(old.getNote());
        copy.setSortOrder(old.getSortOrder());
        String suffix = newSuffix();
        String readable = old.getSlugSuffix() != null && old.getSlug().endsWith("-" + old.getSlugSuffix())
                ? old.getSlug().substring(0, old.getSlug().length() - old.getSlugSuffix().length() - 1)
                : old.getSlug();
        copy.setSlug(freeSlug(readable + "-" + suffix));
        copy.setSlugSuffix(suffix);
        BookingLinkEntity saved = links.save(copy);
        for (BookingLinkStartTimesEntity row : startTimes.findByLink(old.getId())) {
            startTimes.save(new BookingLinkStartTimesEntity(new BookingLinkStartTimesId(saved.getId(), row.getId().date()), row.getStartTimes()));
        }
        if (old.getRevokedAt() == null) {
            old.setRevokedAt(clock.instant());
        }
        old.setReplacedByLinkId(saved.getId());
        links.save(old);
        return saved.toView();
    }

    /** Sets or clears the expiry and the booking limit; a link that was used up works again if the limit is raised. */
    @Transactional
    public BookingLinkView updateAccess(UUID id, Instant expiresAt, Integer maxBookings) {
        BookingLinkEntity entity = links.findById(id).orElseThrow(() -> ApplicationException.notFound("Link not found."));
        if (maxBookings != null && maxBookings < 1) {
            throw ApplicationException.badRequest("The booking limit must be at least 1.");
        }
        entity.setExpiresAt(expiresAt);
        entity.setMaxBookings(maxBookings);
        return links.save(entity).toView();
    }

    @Transactional
    public BookingLinkView createPersonal(PersonalLinkCommand command) {
        ClientGroupView group = groups.get(command.groupId());
        if (command.clientId() == null) {
            throw ApplicationException.badRequest("Choose a client.");
        }
        Integer max = command.maxBookings() == null ? Integer.valueOf(1) : command.maxBookings();
        if (max < 1) {
            throw ApplicationException.badRequest("The booking limit must be at least 1.");
        }
        if (command.expiresAt() != null && !command.expiresAt().isAfter(clock.instant())) {
            throw ApplicationException.badRequest("The expiry must be in the future.");
        }
        BookingLinkEntity entity = new BookingLinkEntity();
        entity.setGroupId(group.id());
        String name = command.name() != null && !command.name().isBlank() ? command.name().trim() : defaultLinkName(group);
        entity.setName(name);
        String suffix = newSuffix();
        entity.setSlug(freeSlug(CatalogService.slugify(name) + "-" + suffix));
        entity.setSlugSuffix(suffix);
        entity.setListed(false);
        entity.setActive(true);
        entity.setClientId(command.clientId());
        entity.setExpiresAt(command.expiresAt());
        entity.setMaxBookings(max);
        entity.setNote(blankToNull(command.note()));
        entity.setSortOrder(links.maxSortOrder() + 1);
        Set<UUID> serviceIds = command.serviceIds() == null ? Set.of() : command.serviceIds();
        validateServiceRestriction(group, serviceIds);
        entity.setServiceIds(new HashSet<>(serviceIds));
        BookingLinkEntity saved = links.save(entity);
        saveStartTimes(saved.getId(), command.startTimes());
        return saved.toView();
    }

    /** Revokes every personal link of a client who may no longer book online. */
    @Transactional
    public int revokePersonalLinksOf(UUID clientId) {
        Instant now = clock.instant();
        int count = 0;
        for (BookingLinkEntity link : links.findByClientIdOrderByCreatedAtDesc(clientId)) {
            if (link.getRevokedAt() == null) {
                link.setRevokedAt(now);
                links.save(link);
                count++;
            }
        }
        return count;
    }

    /** Counts a booking against the link; refuses (404, like any inactive link) when it was just used up. */
    @Transactional
    public void recordBooking(UUID linkId) {
        if (links.countBooking(linkId, clock.instant()) == 0) {
            throw ApplicationException.notFound(LINK_GONE);
        }
    }

    // ---- internals -----------------------------------------------------------------------------------------

    private void applyFields(BookingLinkEntity entity, ClientGroupView group, LinkCommand command) {
        String name = command.name() == null ? "" : command.name().trim();
        if (name.isEmpty()) {
            throw ApplicationException.badRequest("The link needs a title.");
        }
        RuleSet ruleSet = command.rules() == null ? RuleSet.EMPTY : command.rules();
        RuleValidation.validate(ruleSet, surveys);
        Set<UUID> serviceIds = command.serviceIds() == null ? Set.of() : command.serviceIds();
        validateServiceRestriction(group, serviceIds);
        validateSelection(group, ruleSet, serviceIds);
        entity.setName(name);
        entity.setDescription(blankToNull(command.description()));
        entity.setListed(command.listed());
        entity.setActive(command.active());
        entity.setNote(blankToNull(command.note()));
        entity.getRules().apply(ruleSet);
        entity.setServiceIds(new HashSet<>(serviceIds));
    }

    private void validateServiceRestriction(ClientGroupView group, Set<UUID> serviceIds) {
        if (serviceIds.isEmpty()) {
            return;
        }
        Set<UUID> inGroup = new HashSet<>();
        groups.servicesOf(group.id()).forEach(s -> inGroup.add(s.serviceId()));
        if (!inGroup.containsAll(serviceIds)) {
            throw ApplicationException.badRequest("A link can only offer services that its group offers.");
        }
    }

    private void validateSelection(ClientGroupView group, RuleSet linkRules, Set<UUID> restriction) {
        if (linkRules.serviceSelection() != ServiceSelection.PRESET) {
            return;
        }
        UUID service = EffectiveBookingRules.resolve(rules.businessRules(), group.rules(), linkRules, null).defaultServiceId();
        boolean offered = service != null
                && groups.servicesOf(group.id()).stream().anyMatch(s -> s.serviceId().equals(service))
                && (restriction.isEmpty() || restriction.contains(service));
        if (!offered) {
            throw ApplicationException.badRequest("The service this link always books must be one the link offers.");
        }
    }

    private void saveStartTimes(UUID linkId, Map<LocalDate, List<LocalTime>> times) {
        startTimes.deleteByLink(linkId);
        if (times == null) {
            return;
        }
        times.forEach((date, list) -> {
            if (list == null || list.isEmpty()) {
                return;
            }
            LocalTime[] sorted = new ArrayList<>(new java.util.TreeSet<>(list)).toArray(new LocalTime[0]);
            startTimes.save(new BookingLinkStartTimesEntity(new BookingLinkStartTimesId(linkId, date), sorted));
        });
    }

    private String defaultLinkName(ClientGroupView group) {
        return links.findByGroupIdOrderBySortOrderAscNameAsc(group.id()).stream()
                .filter(l -> l.getClientId() == null).map(BookingLinkEntity::getName).findFirst().orElse(group.name());
    }

    private static String readablePart(String slug, String name) {
        String readable = slug == null || slug.isBlank() ? CatalogService.slugify(name == null ? "" : name) : slug.trim();
        if (!SLUG.matcher(readable).matches() || readable.length() > 80) {
            throw ApplicationException.badRequest("The link address can only contain lowercase letters, digits and hyphens.");
        }
        return readable;
    }

    private String freeSlug(String base) {
        String candidate = base;
        for (int i = 2; links.existsBySlug(candidate); i++) {
            candidate = base + "-" + i;
        }
        return candidate;
    }

    private static String newSuffix() {
        StringBuilder suffix = new StringBuilder(SUFFIX_LENGTH);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            suffix.append(SUFFIX_ALPHABET.charAt(RANDOM.nextInt(SUFFIX_ALPHABET.length())));
        }
        return suffix.toString();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
