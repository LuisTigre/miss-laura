package com.tigtech.misslaura.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SignupRequestRepository extends JpaRepository<SignupRequestEntity, UUID> {

    List<SignupRequestEntity> findByStatusOrderByCreatedAtDesc(String status);

    long countByEmailIgnoreCaseAndCreatedAtAfter(String email, Instant after);

    long countByCreatedAtAfter(Instant after);
}
