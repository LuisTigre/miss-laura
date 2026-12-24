package com.tigtech.misslaura.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface GroupServiceRepository extends JpaRepository<GroupServiceEntity, GroupServiceId> {

    @Query("select g from GroupServiceEntity g where g.id.groupId = :groupId order by g.sortOrder")
    List<GroupServiceEntity> findByGroup(@Param("groupId") UUID groupId);

    @Query("select g from GroupServiceEntity g where g.id.serviceId = :serviceId")
    List<GroupServiceEntity> findByService(@Param("serviceId") UUID serviceId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GroupServiceEntity g where g.id.groupId = :groupId")
    void deleteByGroup(@Param("groupId") UUID groupId);
}
