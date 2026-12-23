package com.tigtech.misslaura.scheduling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StaffMemberRepository extends JpaRepository<StaffMemberEntity, UUID> {

    List<StaffMemberEntity> findAllByOrderBySortOrderAscNameAsc();

    boolean existsByActiveTrue();
}
