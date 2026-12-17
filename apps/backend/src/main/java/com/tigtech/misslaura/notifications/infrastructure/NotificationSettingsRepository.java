package com.tigtech.misslaura.notifications.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NotificationSettingsRepository extends JpaRepository<NotificationSettingsEntity, UUID> {

    Optional<NotificationSettingsEntity> findFirstBy();
}
