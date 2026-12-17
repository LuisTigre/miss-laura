package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SegmentRepository extends JpaRepository<SegmentEntity, UUID> {

    List<SegmentEntity> findAllByOrderByNameAsc();
}
