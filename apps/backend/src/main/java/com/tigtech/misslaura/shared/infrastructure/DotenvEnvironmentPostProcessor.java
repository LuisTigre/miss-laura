package com.tigtech.misslaura.shared.infrastructure;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads a local {@code .env} file into the Spring environment.
 * Values already set in the process environment stay in place. The file itself is not committed.
 */
public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor, org.springframework.boot.EnvironmentPostProcessor, Ordered {

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Path path : candidates()) {
            if (!Files.isRegularFile(path)) {
                continue;
            }
            load(path, values);
        }
        if (!values.isEmpty()) {
            environment.getPropertySources().addLast(new MapPropertySource("localDotenv", values));
            System.err.println("Loaded " + values.size() + " local env keys before application properties.");
        }
    }

    private static List<Path> candidates() {
        Path cwd = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        return List.of(
                cwd.resolve(".env"),
                cwd.resolve("apps").resolve("backend").resolve(".env"),
                cwd.getParent() == null ? cwd.resolve(".env") : cwd.getParent().resolve("apps").resolve("backend").resolve(".env")
        );
    }

    private static void load(Path path, Map<String, Object> values) {
        try {
            for (String line : Files.readAllLines(path)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("export ")) {
                    trimmed = trimmed.substring("export ".length()).trim();
                }
                int split = trimmed.indexOf('=');
                if (split <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, split).trim();
                String value = stripQuotes(trimmed.substring(split + 1).trim());
                if (!key.isEmpty() && !values.containsKey(key)) {
                    values.put(key, value);
                }
            }
        } catch (IOException ex) {
            // A missing or unreadable local env file should not stop startup.
        }
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
