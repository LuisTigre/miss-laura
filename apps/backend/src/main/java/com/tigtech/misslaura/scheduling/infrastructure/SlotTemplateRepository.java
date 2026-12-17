package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SlotTemplateRepository extends JpaRepository<SlotTemplateEntity, UUID> {

    List<SlotTemplateEntity> findByGroupIdOrderByDayOfWeekAscStartTimeAsc(UUID groupId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SlotTemplateEntity s where s.groupId = :groupId")
    void deleteByGroup(@Param("groupId") UUID groupId);
}
