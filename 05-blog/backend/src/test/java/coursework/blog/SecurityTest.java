package coursework.blog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auth0.jwt.exceptions.JWTVerificationException;
import org.junit.jupiter.api.Test;

class SecurityTest {
    @Test
    void passwordMatchesOnlyItsOwnHash() {
        String hash = Passwords.hash("correct horse");

        assertNotEquals("correct horse", hash);
        assertTrue(Passwords.matches("correct horse", hash));
        assertFalse(Passwords.matches("wrong horse", hash));
        assertFalse(Passwords.matches("x".repeat(100), hash));
    }

    @Test
    void missingUserNeverMatches() {
        assertFalse(Passwords.matches("not a real password", null));
    }

    @Test
    void tokenIsAcceptedOnlyWithTheSameSecret() {
        String token = new Tokens("a".repeat(32)).create("ana");

        assertEquals("ana", new Tokens("a".repeat(32)).verifyAndGetUsername(token));
        assertThrows(JWTVerificationException.class,
                () -> new Tokens("b".repeat(32)).verifyAndGetUsername(token));
    }
}
