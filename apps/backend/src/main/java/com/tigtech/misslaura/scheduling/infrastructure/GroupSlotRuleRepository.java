package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface GroupSlotRuleRepository extends JpaRepository<GroupSlotRuleEntity, UUID> {

    List<GroupSlotRuleEntity> findByGroupId(UUID groupId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GroupSlotRuleEntity r where r.groupId = :groupId")
    void deleteByGroup(@Param("groupId") UUID groupId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GroupSlotRuleEntity r where r.slotId in :slotIds")
    void deleteBySlots(@Param("slotIds") List<UUID> slotIds);
}
