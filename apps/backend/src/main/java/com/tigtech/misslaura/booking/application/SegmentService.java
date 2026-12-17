package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.SegmentFilter;
import com.tigtech.misslaura.booking.infrastructure.SegmentEntity;
import com.tigtech.misslaura.booking.infrastructure.SegmentRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Saved filters of the Clients page ("segments"), each with a live count of who matches today. */
@Service
public class SegmentService {

    private static final int MAX_NAME = 120;

    private final SegmentRepository segments;
    private final ClientDirectoryService directory;
    private final CatalogService catalog;
    private final ClientGroupService groups;

    public SegmentService(SegmentRepository segments, ClientDirectoryService directory, CatalogService catalog, ClientGroupService groups) {
        this.segments = segments;
        this.directory = directory;
        this.catalog = catalog;
        this.groups = groups;
    }

    /**
     * A segment with who matches it now: {@code count} is everyone, {@code campaignCount} only those who agreed to hear from
     * the owner, which is what a campaign export would contain.
     */
    public record Segment(UUID id, String name, SegmentFilter filter, int count, int campaignCount) {
    }

    public record Counts(int count, int campaignCount) {
    }

    @Transactional(readOnly = true)
    public List<Segment> list() {
        ClientDirectoryService.Book book = directory.book();
        return segments.findAllByOrderByNameAsc().stream().map(s -> segment(s, book)).toList();
    }

    @Transactional(readOnly = true)
    public Segment get(UUID id) {
        return segment(load(id), directory.book());
    }

    @Transactional
    public Segment create(String name, SegmentFilter filter) {
        SegmentEntity entity = new SegmentEntity();
        fill(entity, name, filter);
        return segment(segments.save(entity), directory.book());
    }

    @Transactional
    public Segment update(UUID id, String name, SegmentFilter filter) {
        SegmentEntity entity = load(id);
        fill(entity, name, filter);
        return segment(segments.save(entity), directory.book());
    }

    @Transactional
    public void delete(UUID id) {
        segments.delete(load(id));
    }

    /** Who a filter matches today, without saving it (the live count while the owner edits it). */
    @Transactional(readOnly = true)
    public Counts preview(SegmentFilter filter) {
        validate(filter);
        ClientDirectoryService.Book book = directory.book();
        return new Counts(book.count(filter), book.count(filter.withConsent()));
    }

    private Segment segment(SegmentEntity entity, ClientDirectoryService.Book book) {
        SegmentFilter filter = entity.filter();
        return new Segment(entity.getId(), entity.getName(), filter, book.count(filter), book.count(filter.withConsent()));
    }

    private void fill(SegmentEntity entity, String name, SegmentFilter filter) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) {
            throw ApplicationException.badRequest("Please name the segment.");
        }
        if (clean.length() > MAX_NAME) {
            throw ApplicationException.badRequest("That name is too long.");
        }
        validate(filter);
        entity.setName(clean);
        entity.applyFilter(filter);
    }

    private void validate(SegmentFilter filter) {
        for (UUID serviceId : filter.serviceIds()) {
            if (catalog.findById(serviceId).isEmpty()) {
                throw ApplicationException.badRequest("One of the services does not exist.");
            }
        }
        if (filter.groupId() != null && groups.find(filter.groupId()).isEmpty()) {
            throw ApplicationException.badRequest("That group does not exist.");
        }
        if (filter.notSeenForMonths() != null && (filter.notSeenForMonths() < 1 || filter.notSeenForMonths() > 120)) {
            throw ApplicationException.badRequest("\"Not seen for\" must be between 1 and 120 months.");
        }
        if ((filter.minVisits() != null && filter.minVisits() < 0) || (filter.maxVisits() != null && filter.maxVisits() < 0)) {
            throw ApplicationException.badRequest("The number of visits cannot be negative.");
        }
        if ((filter.minPoints() != null && filter.maxPoints() != null && filter.minPoints() > filter.maxPoints())) {
            throw ApplicationException.badRequest("The lowest points balance cannot be above the highest.");
        }
        if (filter.minVisits() != null && filter.maxVisits() != null && filter.minVisits() > filter.maxVisits()) {
            throw ApplicationException.badRequest("The fewest visits cannot be more than the most visits.");
        }
        if (filter.lastVisitBefore() != null && filter.lastVisitAfter() != null && !filter.lastVisitAfter().isBefore(filter.lastVisitBefore())) {
            throw ApplicationException.badRequest("\"Last visit after\" must be earlier than \"last visit before\".");
        }
    }

    private SegmentEntity load(UUID id) {
        return segments.findById(id).orElseThrow(() -> ApplicationException.notFound("Segment not found."));
    }
}
