package com.tigtech.misslaura.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TenantRepository extends JpaRepository<TenantEntity, UUID> {

    Optional<TenantEntity> findBySlugIgnoreCase(String slug);

    Optional<TenantEntity> findFirstByLegacyTrue();

    List<TenantEntity> findByActiveTrue();

    List<TenantEntity> findAllByOrderByCreatedAtAsc();

    boolean existsBySlugIgnoreCase(String slug);
}
