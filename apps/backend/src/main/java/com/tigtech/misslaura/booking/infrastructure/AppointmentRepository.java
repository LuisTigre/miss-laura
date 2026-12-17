package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<AppointmentEntity, UUID> {

    @Query("select a from AppointmentEntity a join fetch a.client where a.cancelToken = :token")
    Optional<AppointmentEntity> findByCancelToken(@Param("token") String token);

    @Query("select a from AppointmentEntity a join fetch a.client where a.id = :id")
    Optional<AppointmentEntity> findWithClient(@Param("id") UUID id);

    @Query("""
            select a from AppointmentEntity a
            where a.staffId = :staffId and a.status in :statuses and a.startAt < :to and a.endAt > :from
            """)
    List<AppointmentEntity> findOverlapping(@Param("staffId") UUID staffId, @Param("from") Instant from, @Param("to") Instant to,
                                            @Param("statuses") Collection<AppointmentStatus> statuses);

    @Query("""
            select a from AppointmentEntity a
            where a.staffId = :staffId and a.status in :statuses and a.startAt < :to and a.endAt > :from and a.id <> :excluded
            """)
    List<AppointmentEntity> findOverlappingExcluding(@Param("staffId") UUID staffId, @Param("from") Instant from,
                                                     @Param("to") Instant to,
                                                     @Param("statuses") Collection<AppointmentStatus> statuses,
                                                     @Param("excluded") UUID excluded);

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
}
