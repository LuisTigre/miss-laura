package com.tigtech.misslaura.booking.domain;

/** Average rating over the reviews the public can see. {@code average} is 0 when there are none. */
public record ReviewSummary(double average, int count) {
}
