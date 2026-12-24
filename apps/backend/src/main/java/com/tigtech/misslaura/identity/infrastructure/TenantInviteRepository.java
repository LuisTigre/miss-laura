package com.tigtech.misslaura.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TenantInviteRepository extends JpaRepository<TenantInviteEntity, UUID> {

    Optional<TenantInviteEntity> findByToken(String token);

    List<TenantInviteEntity> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);
}
