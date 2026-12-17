package com.tigtech.misslaura.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Instant;

/** Monday 2027-01-04, 08:00 in Warsaw. */
@TestConfiguration
public class TestClockConfig {

    public static final Instant DEFAULT_NOW = Instant.parse("2027-01-04T07:00:00Z");

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock(DEFAULT_NOW);
    }
}
