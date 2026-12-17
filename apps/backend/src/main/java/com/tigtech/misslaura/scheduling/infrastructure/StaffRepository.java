package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffRepository extends JpaRepository<StaffEntity, UUID> {

    List<StaffEntity> findAllByOrderBySortOrderAscCreatedAtAscIdAsc();

    Optional<StaffEntity> findFirstByActiveTrueOrderBySortOrderAscCreatedAtAscIdAsc();
}
