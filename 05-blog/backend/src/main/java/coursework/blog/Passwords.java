package coursework.blog;

import at.favre.lib.crypto.bcrypt.BCrypt;
import at.favre.lib.crypto.bcrypt.LongPasswordStrategies;
import java.nio.charset.StandardCharsets;

/** Hashes and checks passwords with bcrypt. */
final class Passwords {
    /** bcrypt ignores everything after this many bytes. */
    static final int MAX_BYTES = 72;
    private static final int COST = 12;
    // Checked when the user does not exist, so that both cases take about the same time.
    private static final String DUMMY_HASH = hash("not a real password");

    private Passwords() {
    }

    static String hash(String password) {
        return BCrypt.withDefaults().hashToString(COST, password.toCharArray());
    }

    /** Compares a password with a stored hash. A null hash never matches. */
    static boolean matches(String password, String hash) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return false;
        }
        boolean verified = BCrypt.verifyer(BCrypt.Version.VERSION_2A,
                        LongPasswordStrategies.truncate(BCrypt.Version.VERSION_2A))
                .verify(password.toCharArray(), hash == null ? DUMMY_HASH : hash)
                .verified;
        return verified && hash != null;
    }
}
