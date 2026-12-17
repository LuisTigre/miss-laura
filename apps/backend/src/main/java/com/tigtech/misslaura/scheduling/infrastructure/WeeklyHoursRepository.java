package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WeeklyHoursRepository extends JpaRepository<WeeklyHoursEntity, UUID> {

    List<WeeklyHoursEntity> findAllByOrderByDayOfWeekAscStartTimeAsc();
}
