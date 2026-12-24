package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StaffServiceRepository extends JpaRepository<StaffServiceEntity, StaffServiceEntity.Key> {

    @Query("select s from StaffServiceEntity s")
    List<StaffServiceEntity> findAllLinks();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StaffServiceEntity s where s.key.staffId = :staffId")
    void deleteByStaff(@Param("staffId") UUID staffId);
}
