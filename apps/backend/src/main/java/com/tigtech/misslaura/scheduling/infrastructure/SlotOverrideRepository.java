package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SlotOverrideRepository extends JpaRepository<SlotOverrideEntity, UUID> {

    /** Overrides in the date range that apply to the group: its own and the all-groups ones. */
    @Query("""
            select o from SlotOverrideEntity o
            where o.date between :from and :to and (o.groupId is null or o.groupId = :groupId)
            order by o.date
            """)
    List<SlotOverrideEntity> findForGroup(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("groupId") UUID groupId);

    @Query("select o from SlotOverrideEntity o where o.date between :from and :to order by o.date")
    List<SlotOverrideEntity> findAllBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    Optional<SlotOverrideEntity> findByDateAndGroupId(LocalDate date, UUID groupId);

    @Query("select o from SlotOverrideEntity o where o.date = :date and o.groupId is null")
    Optional<SlotOverrideEntity> findAllGroupsOn(@Param("date") LocalDate date);
}
