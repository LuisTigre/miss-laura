package com.tigtech.misslaura.notifications.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GoogleConnectionRepository extends JpaRepository<GoogleConnectionEntity, UUID> {

    /** The current business's connection; there is at most one. */
    Optional<GoogleConnectionEntity> findFirstBy();
}
