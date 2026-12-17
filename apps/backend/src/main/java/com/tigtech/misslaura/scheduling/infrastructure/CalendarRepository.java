package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CalendarRepository extends JpaRepository<CalendarEntity, UUID> {

    List<CalendarEntity> findAllByOrderBySortOrderAscNameAsc();

    List<CalendarEntity> findByActiveTrueOrderBySortOrderAscNameAsc();

    @Query("select coalesce(max(c.sortOrder), -1) from CalendarEntity c")
    int maxSortOrder();
}
