package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SurveyQuestionRepository extends JpaRepository<SurveyQuestionEntity, UUID> {

    List<SurveyQuestionEntity> findBySurveyIdOrderBySortOrderAscIdAsc(UUID surveyId);

    List<SurveyQuestionEntity> findBySurveyIdInOrderBySortOrderAscIdAsc(Collection<UUID> surveyIds);

    @Modifying
    @Query("delete from SurveyQuestionEntity q where q.surveyId = :surveyId")
    void deleteBySurvey(@Param("surveyId") UUID surveyId);
}
