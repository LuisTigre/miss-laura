package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.StoredAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<AppointmentEntity, UUID> {

    @Query("select a from AppointmentEntity a join fetch a.client where a.cancelToken = :token")
    Optional<AppointmentEntity> findByCancelToken(@Param("token") String token);

    @Query("select a from AppointmentEntity a join fetch a.client where a.id = :id")
    Optional<AppointmentEntity> findWithClient(@Param("id") UUID id);

    @Query("""
            select a from AppointmentEntity a
            where a.status in :statuses and a.startAt < :to and a.endAt > :from
            """)
    List<AppointmentEntity> findOverlapping(@Param("from") Instant from, @Param("to") Instant to,
                                            @Param("statuses") Collection<AppointmentStatus> statuses);

    @Query("""
            select a from AppointmentEntity a
            where a.status in :statuses and a.startAt < :to and a.endAt > :from and a.id <> :excluded
            """)
    List<AppointmentEntity> findOverlappingExcluding(@Param("from") Instant from, @Param("to") Instant to,
                                                     @Param("statuses") Collection<AppointmentStatus> statuses,
                                                     @Param("excluded") UUID excluded);

    @Query("""
            select a from AppointmentEntity a
            where a.calendarId = :calendarId and a.status in :statuses and a.startAt < :to and a.endAt > :from
            """)
    List<AppointmentEntity> findOverlappingOnCalendar(@Param("calendarId") UUID calendarId, @Param("from") Instant from,
                                                      @Param("to") Instant to, @Param("statuses") Collection<AppointmentStatus> statuses);

    @Query("""
            select a from AppointmentEntity a
            where a.calendarId = :calendarId and a.status in :statuses and a.startAt < :to and a.endAt > :from and a.id <> :excluded
            """)
    List<AppointmentEntity> findOverlappingOnCalendarExcluding(@Param("calendarId") UUID calendarId, @Param("from") Instant from,
                                                               @Param("to") Instant to, @Param("statuses") Collection<AppointmentStatus> statuses,
                                                               @Param("excluded") UUID excluded);

    /** Appointments of a group that still hold a time from {@code now} on. */
    @Query("""
            select a from AppointmentEntity a
            where a.groupId = :groupId and a.status in :statuses and a.guardEndAt > :now
            order by a.startAt
            """)
    List<AppointmentEntity> findHoldingOfGroupFrom(@Param("groupId") UUID groupId, @Param("now") Instant now,
                                                   @Param("statuses") Collection<AppointmentStatus> statuses);

    /** Appointments on a calendar that still hold a time from {@code now} on. */
    @Query("""
            select a from AppointmentEntity a
            where a.calendarId = :calendarId and a.status in :statuses and a.guardEndAt > :now
            order by a.startAt
            """)
    List<AppointmentEntity> findHoldingOnCalendarFrom(@Param("calendarId") UUID calendarId, @Param("now") Instant now,
                                                      @Param("statuses") Collection<AppointmentStatus> statuses);

    @Query("""
            select a from AppointmentEntity a join fetch a.client
            where a.startAt < :to and a.endAt > :from
            order by a.startAt
            """)
    List<AppointmentEntity> findInRange(@Param("from") Instant from, @Param("to") Instant to);

    @Query("""
            select a from AppointmentEntity a join fetch a.client
            where a.status = com.tigtech.misslaura.booking.domain.AppointmentStatus.AWAITING_PAYMENT and a.paymentExpiresAt <= :now
            """)
    List<AppointmentEntity> findPaymentHoldsExpiredBy(@Param("now") Instant now);

    @Query("select a from AppointmentEntity a join fetch a.client where a.client.id = :clientId order by a.startAt desc")
    List<AppointmentEntity> findByClient(@Param("clientId") UUID clientId);

    /** The saved answers of every appointment that has some (used to tell whether a survey question was ever answered). */
    @Query("select a.answers from AppointmentEntity a where a.answers is not null")
    List<Map<String, StoredAnswer>> findAllAnswers();

    /** True when the client has another booking that is not cancelled (so this one is not her first). */
    @Query("""
            select count(a) > 0 from AppointmentEntity a
            where a.client.id = :clientId and a.id <> :excluded and a.status <> com.tigtech.misslaura.booking.domain.AppointmentStatus.CANCELLED
            and a.createdAt < :before
            """)
    boolean hasEarlierBooking(@Param("clientId") UUID clientId, @Param("excluded") UUID excluded, @Param("before") Instant before);

    @Query("select a.client.id from AppointmentEntity a where a.id = :id")
    Optional<UUID> clientIdOf(@Param("id") UUID id);

    /** True when the client has another completed appointment (so this one is not her first completed visit). */
    @Query("""
            select count(a) > 0 from AppointmentEntity a
            where a.client.id = :clientId and a.id <> :excluded and a.status = com.tigtech.misslaura.booking.domain.AppointmentStatus.COMPLETED
            """)
    boolean hasOtherCompleted(@Param("clientId") UUID clientId, @Param("excluded") UUID excluded);
}
