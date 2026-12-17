package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LoyaltyGroupSettingRepository extends JpaRepository<LoyaltyGroupSettingEntity, UUID> {
}
