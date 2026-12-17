package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OpenWindowRepository extends JpaRepository<OpenWindowEntity, UUID> {

    List<OpenWindowEntity> findByGroupIdOrderByDayOfWeekAscStartTimeAsc(UUID groupId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from OpenWindowEntity w where w.groupId = :groupId")
    void deleteByGroup(@Param("groupId") UUID groupId);
}
