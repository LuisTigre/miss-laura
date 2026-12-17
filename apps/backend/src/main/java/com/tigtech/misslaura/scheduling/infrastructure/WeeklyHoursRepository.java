package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface WeeklyHoursRepository extends JpaRepository<WeeklyHoursEntity, UUID> {

    List<WeeklyHoursEntity> findByStaffIdOrderByDayOfWeekAscStartTimeAsc(UUID staffId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WeeklyHoursEntity w where w.staffId = :staffId")
    void deleteAllByStaffId(@Param("staffId") UUID staffId);
}
