package com.tigtech.misslaura.identity.infrastructure;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Makes sure the first business exists. Flyway's V19 creates it on a real database; an empty database built from the
 * entities (tests) gets it here, with a fixed id the tests work in.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DefaultTenantInitializer implements ApplicationRunner {

    public static final UUID DEFAULT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    private final JdbcTemplate jdbc;

    public DefaultTenantInitializer(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer legacy = jdbc.queryForObject("SELECT COUNT(*) FROM booking.tenant WHERE legacy = true", Integer.class);
        if (legacy == null || legacy == 0) {
            jdbc.update("INSERT INTO booking.tenant (id, slug, name, active, legacy, created_at) VALUES (?, 'misslaura', 'Miss Laura', true, true, CURRENT_TIMESTAMP)",
                    DEFAULT_ID);
        }
    }
}
