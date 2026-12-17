package com.tigtech.misslaura.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingLinkRepository extends JpaRepository<BookingLinkEntity, UUID> {

    Optional<BookingLinkEntity> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    List<BookingLinkEntity> findAllByOrderBySortOrderAscNameAsc();

    List<BookingLinkEntity> findByGroupIdOrderBySortOrderAscNameAsc(UUID groupId);

    List<BookingLinkEntity> findByClientIdOrderByCreatedAtDesc(UUID clientId);

    @Query("select coalesce(max(l.sortOrder), -1) from BookingLinkEntity l")
    int maxSortOrder();

    /**
     * Counts one booking against the link, but only while the link is still usable, so two clients racing for the
     * last allowed booking cannot both get it.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update BookingLinkEntity l set l.bookingsCount = l.bookingsCount + 1
            where l.id = :id and l.active = true and l.revokedAt is null
              and (l.expiresAt is null or l.expiresAt > :now)
              and (l.maxBookings is null or l.bookingsCount < l.maxBookings)
            """)
    int countBooking(@Param("id") UUID id, @Param("now") Instant now);
}
