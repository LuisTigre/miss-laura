package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StaffHoursRepository extends JpaRepository<StaffHoursEntity, UUID> {

    @Query("select h from StaffHoursEntity h order by h.dayOfWeek, h.startTime")
    List<StaffHoursEntity> findAllOrdered();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StaffHoursEntity h where h.staffId = :staffId")
    void deleteByStaff(@Param("staffId") UUID staffId);
}
