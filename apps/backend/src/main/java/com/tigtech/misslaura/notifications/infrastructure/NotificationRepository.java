package com.tigtech.misslaura.notifications.infrastructure;

import com.tigtech.misslaura.notifications.domain.NotificationKind;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    List<NotificationEntity> findByStatusAndSendAtLessThanEqualOrderBySendAtAsc(NotificationStatus status, Instant now, Pageable page);

    List<NotificationEntity> findAllByOrderByCreatedAtDesc(Pageable page);

    boolean existsByAppointmentIdAndKind(UUID appointmentId, NotificationKind kind);

    List<NotificationEntity> findByAppointmentIdAndStatusAndKindIn(UUID appointmentId, NotificationStatus status, Collection<NotificationKind> kinds);
}
