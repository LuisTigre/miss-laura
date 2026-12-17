package com.tigtech.misslaura.booking.infrastructure;

import com.tigtech.misslaura.catalog.domain.SurveyDirectory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Lets the catalog and scheduling modules check that a survey exists without knowing about the booking module. */
@Component
class SurveyLookup implements SurveyDirectory {

    private final SurveyRepository surveys;

    SurveyLookup(SurveyRepository surveys) {
        this.surveys = surveys;
    }

    @Override
    public boolean exists(UUID surveyId) {
        return surveyId != null && surveys.existsById(surveyId);
    }
}
