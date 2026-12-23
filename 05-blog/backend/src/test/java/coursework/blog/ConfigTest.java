package coursework.blog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConfigTest {
    private final Map<String, String> environment = new HashMap<>(Map.of(
            "DB_URL", "jdbc:postgresql://localhost/test",
            "DB_USER", "test",
            "DB_PASSWORD", "test",
            "JWT_SECRET", "x".repeat(32)));

    @Test
    void usesDefaultPort() {
        assertEquals(8080, Config.from(environment).port());
    }

    @Test
    void refusesMissingOrShortSecret() {
        environment.put("JWT_SECRET", "x".repeat(31));
        assertThrows(IllegalStateException.class, () -> Config.from(environment));

        environment.remove("JWT_SECRET");
        assertThrows(IllegalStateException.class, () -> Config.from(environment));
    }

    @Test
    void refusesMissingDatabasePassword() {
        environment.put("DB_PASSWORD", " ");
        assertThrows(IllegalStateException.class, () -> Config.from(environment));
    }
}
