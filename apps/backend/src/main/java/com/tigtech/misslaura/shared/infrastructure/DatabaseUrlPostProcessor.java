package com.tigtech.misslaura.shared.infrastructure;

import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Turns a Supabase or Neon {@code postgresql://user:password@host/db} URL into a JDBC URL
 * plus separate credentials. The PostgreSQL driver reads the first colon as
 * host:port, so credentials cannot stay inside the JDBC URL.
 */
public class DatabaseUrlPostProcessor implements EnvironmentPostProcessor, org.springframework.boot.EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (isTestProfile(environment)) {
            return;
        }
        String raw = clean(environment.getProperty("DATABASE_URL"));
        if (raw == null || raw.isBlank() || raw.startsWith("jdbc:")) {
            if (raw != null && raw.startsWith("jdbc:")) {
                environment.getPropertySources().addFirst(new MapPropertySource("databaseUrl", Map.of("spring.datasource.url", raw)));
            }
            return;
        }
        URI uri = URI.create(raw);
        String userInfo = uri.getUserInfo();
        if (userInfo == null || !userInfo.contains(":") || uri.getHost() == null) {
            return;
        }
        int split = userInfo.indexOf(':');
        String username = userInfo.substring(0, split);
        String password = userInfo.substring(split + 1);
        int port = uri.getPort() == -1 ? 5432 : uri.getPort();
        String query = uri.getRawQuery();
        String jdbcUrl = "jdbc:postgresql://" + uri.getHost() + ":" + port + uri.getPath()
                + (query == null || query.isEmpty() ? "" : "?" + query);

        Map<String, Object> values = new HashMap<>();
        values.put("spring.datasource.url", jdbcUrl);
        values.put("spring.datasource.hikari.jdbc-url", jdbcUrl);
        values.put("spring.datasource.username", username);
        values.put("spring.datasource.password", password);
        environment.getPropertySources().addFirst(new MapPropertySource("databaseUrl", values));
    }

    /**
     * The value as pasted into a settings file can keep quotes or spaces around it ("postgresql://..."), which are
     * not part of the address.
     */
    static String clean(String value) {
        if (value == null) {
            return null;
        }
        String v = value.strip();
        while (v.length() >= 1 && (v.charAt(0) == '"' || v.charAt(0) == '\'')) {
            v = v.substring(1).strip();
        }
        while (v.length() >= 1 && (v.endsWith("\"") || v.endsWith("'"))) {
            v = v.substring(0, v.length() - 1).strip();
        }
        return v;
    }

    private static boolean isTestProfile(ConfigurableEnvironment environment) {
        if (Arrays.asList(environment.getActiveProfiles()).contains("test")) {
            return true;
        }
        String profiles = environment.getProperty("spring.profiles.active", "");
        return Arrays.stream(profiles.split(",")).map(String::trim).anyMatch("test"::equals);
    }
}
