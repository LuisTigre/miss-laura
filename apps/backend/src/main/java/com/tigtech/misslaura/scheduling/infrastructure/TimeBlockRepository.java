package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TimeBlockRepository extends JpaRepository<TimeBlockEntity, UUID> {

    @Query("select b from TimeBlockEntity b where b.startAt < :to and b.endAt > :from order by b.startAt")
    List<TimeBlockEntity> findOverlapping(@Param("from") Instant from, @Param("to") Instant to);

    /** Time off that closes the whole business or this one calendar. */
    @Query("""
            select b from TimeBlockEntity b
            where b.startAt < :to and b.endAt > :from and (b.calendarId is null or b.calendarId = :calendarId)
            order by b.startAt
            """)
    List<TimeBlockEntity> findOverlappingForCalendar(@Param("from") Instant from, @Param("to") Instant to,
                                                     @Param("calendarId") UUID calendarId);
}
