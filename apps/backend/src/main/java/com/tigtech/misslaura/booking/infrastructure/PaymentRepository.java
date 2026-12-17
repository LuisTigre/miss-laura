package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.booking.domain.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByProviderSessionId(String providerSessionId);

    List<PaymentEntity> findByAppointmentIdAndStatus(UUID appointmentId, PaymentStatus status);

    List<PaymentEntity> findByAppointmentIdOrderByCreatedAtDesc(UUID appointmentId);
}
