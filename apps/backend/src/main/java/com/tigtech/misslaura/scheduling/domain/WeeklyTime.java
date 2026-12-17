package com.tigtech.misslaura.scheduling.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** One fixed start time on a weekday, as a wall-clock time in the business time zone. */
public record WeeklyTime(DayOfWeek day, LocalTime time) {
}
