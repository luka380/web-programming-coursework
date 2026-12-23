package coursework.blog;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Settings read from environment variables. Secrets have no default values. */
record Config(String databaseUrl, String databaseUser, String databasePassword, String jwtSecret, int port) {
    private static final int MIN_SECRET_BYTES = 32;

    static Config from(Map<String, String> environment) {
        String jwtSecret = required(environment, "JWT_SECRET");
        if (jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes long");
        }
        return new Config(
                required(environment, "DB_URL"),
                required(environment, "DB_USER"),
                required(environment, "DB_PASSWORD"),
                jwtSecret,
                port(environment));
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing environment variable " + name + ". See README.md.");
        }
        return value;
    }

    private static int port(Map<String, String> environment) {
        String value = environment.getOrDefault("PORT", "8080");
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("PORT must be a number");
        }
    }
}
