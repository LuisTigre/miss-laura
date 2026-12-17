package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AppointmentServiceRepository extends JpaRepository<AppointmentServiceEntity, UUID> {

    /** A client's visits: how many and when the last one started. */
    record VisitStat(UUID clientId, long visits, Instant lastVisit) {
    }

    /** One service done at a visit. */
    record DoneRow(UUID clientId, UUID serviceId, String serviceName, Instant createdAt) {
    }

    @Query("""
            select new com.tigtech.misslaura.booking.infrastructure.AppointmentServiceRepository$VisitStat(a.client.id, count(a), max(a.startAt))
            from AppointmentEntity a
            where a.status in :statuses and a.startAt <= :now
            group by a.client.id
            """)
    List<VisitStat> visitStats(@Param("statuses") Collection<AppointmentStatus> statuses, @Param("now") Instant now);

    @Query("""
            select new com.tigtech.misslaura.booking.infrastructure.AppointmentServiceRepository$DoneRow(a.client.id, s.serviceId, s.serviceName, s.createdAt)
            from AppointmentServiceEntity s join s.appointment a
            where a.status in :statuses and a.startAt <= :now
            """)
    List<DoneRow> servicesDone(@Param("statuses") Collection<AppointmentStatus> statuses, @Param("now") Instant now);
}
