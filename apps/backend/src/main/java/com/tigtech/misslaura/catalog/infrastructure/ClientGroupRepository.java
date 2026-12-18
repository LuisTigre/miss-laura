package com.tigtech.misslaura.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientGroupRepository extends JpaRepository<ClientGroupEntity, UUID> {

    List<ClientGroupEntity> findAllByOrderBySortOrderAscNameAsc();

    java.util.Optional<ClientGroupEntity> findFirstByDefaultGroupTrue();

    Optional<ClientGroupEntity> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    List<ClientGroupEntity> findByCalendarId(UUID calendarId);

    @Query("select coalesce(max(g.sortOrder), -1) from ClientGroupEntity g")
    int maxSortOrder();
}
