package com.tigtech.misslaura.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TenantMemberRepository extends JpaRepository<TenantMemberEntity, UUID> {

    List<TenantMemberEntity> findByTenantIdOrderByCreatedAtAsc(UUID tenantId);
}
