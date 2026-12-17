package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.ClientSnapshot;
import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.booking.domain.CsvWriter;
import com.tigtech.misslaura.booking.domain.SegmentFilter;
import com.tigtech.misslaura.booking.domain.SegmentMatcher;
import com.tigtech.misslaura.booking.infrastructure.AppointmentServiceRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.catalog.domain.ClientGroupView;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Clients page: every client with her group, services done, visits and last visit, narrowed by a filter, and the CSV
 * of that list. A visit is a booking that took place: confirmed or completed and already started. A campaign export
 * never includes a client who did not agree to hear from the owner.
 */
@Service
public class ClientDirectoryService {

    static final List<AppointmentStatus> VISIT_STATUSES = List.of(AppointmentStatus.CONFIRMED, AppointmentStatus.COMPLETED);

    private static final List<String> CSV_HEADER = List.of("Name", "Phone", "Email", "Instagram", "Group", "Services", "Last visit");

    private final ClientRepository clients;
    private final AppointmentServiceRepository stats;
    private final ClientGroupService groups;
    private final CatalogService catalog;
    private final BusinessSettingsService settings;
    private final LoyaltyService loyalty;
    private final Clock clock;

    public ClientDirectoryService(ClientRepository clients, AppointmentServiceRepository stats, ClientGroupService groups,
                                  CatalogService catalog, BusinessSettingsService settings, LoyaltyService loyalty, Clock clock) {
        this.loyalty = loyalty;
        this.clients = clients;
        this.stats = stats;
        this.groups = groups;
        this.catalog = catalog;
        this.settings = settings;
        this.clock = clock;
    }

    /** One service a client has had, and how many times. */
    public record DoneSummary(UUID serviceId, String name, int times) {
    }

    public record Row(ClientView client, String groupName, List<DoneSummary> servicesDone, int visits, Instant lastVisit, long points) {
    }

    public enum ExportPurpose {
        /** Her own records: everyone in the list, labelled as not for marketing. */
        RECORDS,
        /** A mailing: only clients who agreed to hear from her. */
        CAMPAIGN
    }

    public record Export(String filename, String csv, int rows) {
    }

    /** Everything a segment needs, read once so that several filters can be counted from one pass. */
    public static final class Book {
        private final List<ClientEntity> all;
        private final Map<UUID, ClientSnapshot> snapshots;
        private final Map<UUID, Map<UUID, Integer>> doneTimes;
        private final Map<UUID, String> serviceNames;
        private final LocalDate today;
        private final ZoneId zone;

        private Book(List<ClientEntity> all, Map<UUID, ClientSnapshot> snapshots, Map<UUID, Map<UUID, Integer>> doneTimes,
                     Map<UUID, String> serviceNames, LocalDate today, ZoneId zone) {
            this.all = all;
            this.snapshots = snapshots;
            this.doneTimes = doneTimes;
            this.serviceNames = serviceNames;
            this.today = today;
            this.zone = zone;
        }

        public int count(SegmentFilter filter) {
            return (int) matching(filter).count();
        }

        private java.util.stream.Stream<ClientEntity> matching(SegmentFilter filter) {
            return all.stream().filter(c -> SegmentMatcher.matches(filter, snapshots.get(c.getId()), today, zone));
        }
    }

    @Transactional(readOnly = true)
    public Book book() {
        Instant now = clock.instant();
        ZoneId zone = settings.get().zone();
        List<ClientEntity> all = clients.findAllByOrderByFullNameAsc();
        Map<UUID, AppointmentServiceRepository.VisitStat> visits = new HashMap<>();
        stats.visitStats(VISIT_STATUSES, now).forEach(v -> visits.put(v.clientId(), v));
        Map<UUID, Map<UUID, Integer>> doneTimes = new HashMap<>();
        Map<UUID, String> names = new HashMap<>();
        catalog.listAll().forEach(s -> names.put(s.id(), s.name()));
        for (AppointmentServiceRepository.DoneRow row : stats.servicesDone(VISIT_STATUSES, now)) {
            doneTimes.computeIfAbsent(row.clientId(), k -> new HashMap<>()).merge(row.serviceId(), 1, Integer::sum);
            names.putIfAbsent(row.serviceId(), row.serviceName());
        }
        Map<UUID, Long> points = loyalty.balances();
        Map<UUID, ClientSnapshot> snapshots = new HashMap<>();
        for (ClientEntity c : all) {
            var v = visits.get(c.getId());
            Set<UUID> done = doneTimes.getOrDefault(c.getId(), Map.of()).keySet();
            snapshots.put(c.getId(), new ClientSnapshot(c.getId(), c.getGroupId(), c.isMarketingConsent(),
                    v == null ? 0 : (int) v.visits(), v == null ? null : v.lastVisit(), new HashSet<>(done),
                    points.getOrDefault(c.getId(), 0L)));
        }
        return new Book(all, snapshots, doneTimes, names, now.atZone(zone).toLocalDate(), zone);
    }

    /** Clients matching the filter and, when given, the search text (name, phone, email or Instagram), by name. */
    @Transactional(readOnly = true)
    public List<Row> find(SegmentFilter filter, String query) {
        Book book = book();
        Map<UUID, String> groupNames = groupNames();
        String q = query == null ? "" : query.trim().toLowerCase();
        return book.matching(filter)
                .filter(c -> q.isEmpty() || contains(c, q))
                .map(c -> row(book, groupNames, c))
                .toList();
    }

    /**
     * The CSV for the filter. A campaign export first narrows the filter to clients with consent, so nobody else can reach a
     * mailing through any filter; a records export keeps the list as it is and says so in its file name.
     */
    @Transactional(readOnly = true)
    public Export export(SegmentFilter filter, ExportPurpose purpose, String query, String label) {
        SegmentFilter effective = purpose == ExportPurpose.CAMPAIGN ? filter.withConsent() : filter;
        List<Row> rows = find(effective, query);
        CsvWriter csv = new CsvWriter().row(CSV_HEADER);
        for (Row r : rows) {
            csv.row(new ArrayList<>(java.util.Arrays.asList(r.client().fullName(), r.client().phone(), r.client().email(),
                    r.client().instagram(), r.groupName(),
                    String.join("; ", r.servicesDone().stream().map(DoneSummary::name).toList()),
                    r.lastVisit() == null ? null : r.lastVisit().atZone(settings.get().zone()).toLocalDate().toString())));
        }
        String date = LocalDate.now(clock.withZone(settings.get().zone())).toString();
        String stem = purpose == ExportPurpose.CAMPAIGN ? "campaign-" + slug(label == null ? "clients" : label)
                : "clients-for-own-records-not-for-marketing";
        return new Export(stem + "-" + date + ".csv", csv.toString(), rows.size());
    }

    private Row row(Book book, Map<UUID, String> groupNames, ClientEntity c) {
        ClientSnapshot snapshot = book.snapshots.get(c.getId());
        List<DoneSummary> done = book.doneTimes.getOrDefault(c.getId(), Map.of()).entrySet().stream()
                .map(e -> new DoneSummary(e.getKey(), book.serviceNames.getOrDefault(e.getKey(), "Service"), e.getValue()))
                .sorted(Comparator.comparing(DoneSummary::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new Row(c.toView(), c.getGroupId() == null ? null : groupNames.get(c.getGroupId()), done, snapshot.visits(),
                snapshot.lastVisit(), snapshot.points());
    }

    private Map<UUID, String> groupNames() {
        Map<UUID, String> names = new LinkedHashMap<>();
        for (ClientGroupView g : groups.list()) {
            names.put(g.id(), g.name());
        }
        return names;
    }

    private static boolean contains(ClientEntity c, String q) {
        return has(c.getFullName(), q) || has(c.getEmail(), q) || has(c.getPhone(), q) || has(c.getInstagram(), q);
    }

    private static boolean has(String value, String q) {
        return value != null && value.toLowerCase().contains(q);
    }

    static String slug(String label) {
        String s = label.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return s.isEmpty() ? "clients" : s.length() > 40 ? s.substring(0, 40) : s;
    }
}
