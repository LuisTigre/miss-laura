package com.tigtech.misslaura.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceRepository extends JpaRepository<ServiceEntity, UUID> {

    List<ServiceEntity> findAllByOrderBySortOrderAscNameAsc();

    List<ServiceEntity> findByActiveTrueOrderBySortOrderAscNameAsc();

    Optional<ServiceEntity> findBySlugAndActiveTrue(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("select s.slug from ServiceEntity s")
    List<String> findAllSlugs();

    @Query("select coalesce(max(s.sortOrder), -1) from ServiceEntity s")
    int maxSortOrder();
}
