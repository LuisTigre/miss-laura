package com.tigtech.misslaura.catalog.domain;

import java.util.UUID;

/** Owned by catalog: booking, which sits above it, implements this so a group, link or client can point at a survey. */
public interface SurveyDirectory {

    boolean exists(UUID surveyId);
}
