package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AvailabilityExceptionRepository extends JpaRepository<AvailabilityExceptionEntity, UUID> {

    List<AvailabilityExceptionEntity> findByStaffIdAndDateBetweenOrderByDateAscStartTimeAsc(UUID staffId, LocalDate from, LocalDate to);

    List<AvailabilityExceptionEntity> findByStaffIdAndDateOrderByStartTimeAsc(UUID staffId, LocalDate date);
}
