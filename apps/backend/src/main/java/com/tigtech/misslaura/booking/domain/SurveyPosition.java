package com.tigtech.misslaura.booking.domain;

/** Where the survey sits in the public booking flow. */
public enum SurveyPosition {
    /** Right after the service step, before the calendar. */
    BEFORE_TIME,
    /** After the time is picked, before the contact details. */
    AFTER_TIME
}
