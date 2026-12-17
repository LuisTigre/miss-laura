package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SurveyRepository extends JpaRepository<SurveyEntity, UUID> {

    List<SurveyEntity> findAllByOrderByNameAsc();
}
