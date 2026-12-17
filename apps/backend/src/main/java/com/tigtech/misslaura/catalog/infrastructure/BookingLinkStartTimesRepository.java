package com.tigtech.misslaura.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BookingLinkStartTimesRepository extends JpaRepository<BookingLinkStartTimesEntity, BookingLinkStartTimesId> {

    @Query("select e from BookingLinkStartTimesEntity e where e.id.linkId = :linkId")
    List<BookingLinkStartTimesEntity> findByLink(@Param("linkId") UUID linkId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from BookingLinkStartTimesEntity e where e.id.linkId = :linkId")
    void deleteByLink(@Param("linkId") UUID linkId);
}
