package coursework.blog;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import java.time.Duration;
import java.time.Instant;

/** Creates and verifies the signed tokens that identify logged-in users. */
class Tokens {
    private static final Duration LIFETIME = Duration.ofHours(24);

    private final Algorithm algorithm;
    private final JWTVerifier verifier;

    Tokens(String secret) {
        algorithm = Algorithm.HMAC256(secret);
        verifier = JWT.require(algorithm).build();
    }

    String create(String username) {
        Instant now = Instant.now();
        return JWT.create()
                .withSubject(username)
                .withIssuedAt(now)
                .withExpiresAt(now.plus(LIFETIME))
                .sign(algorithm);
    }

    String verifyAndGetUsername(String token) throws JWTVerificationException {
        return verifier.verify(token).getSubject();
    }
}
