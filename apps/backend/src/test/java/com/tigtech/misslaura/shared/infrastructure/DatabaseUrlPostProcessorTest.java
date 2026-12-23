package com.tigtech.misslaura.shared.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseUrlPostProcessorTest {

    private StandardEnvironment withUrl(String url) {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("t", Map.of("DATABASE_URL", url)));
        new DatabaseUrlPostProcessor().postProcessEnvironment(env, new SpringApplication());
        return env;
    }

    @Test
    void readsAPlainNeonUrl() {
        StandardEnvironment env = withUrl("postgresql://user:p%40ss@ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-x.eu-central-1.aws.neon.tech:5432/neondb?sslmode=require&channel_binding=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("user");
    }

    @Test
    void quotesAndSpacesAroundTheUrlAreNotPartOfIt() {
        for (String pasted : new String[] {"\"postgresql://user:pw@host/db?sslmode=require\"", "'postgresql://user:pw@host/db?sslmode=require'",
                "  \"postgresql://user:pw@host/db?sslmode=require\" "}) {
            StandardEnvironment env = withUrl(pasted);
            assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://host:5432/db?sslmode=require");
            assertThat(env.getProperty("spring.datasource.password")).isEqualTo("pw");
        }
    }
}
