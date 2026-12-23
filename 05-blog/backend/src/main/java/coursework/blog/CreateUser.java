package coursework.blog;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

/** Command-line tool that adds a blog user. The password is typed in, never passed as an argument. */
public class CreateUser {
    private static final int MIN_PASSWORD_LENGTH = 8;

    public static void main(String[] args) throws IOException {
        if (args.length != 1 || !UserRepository.isValidUsername(args[0])) {
            fail("Give one username with " + UserRepository.USERNAME_RULE);
        }
        Config config = Main.loadConfigOrExit();

        String password = readPassword();
        if (password == null || password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > Passwords.MAX_BYTES) {
            fail("The password must have at least " + MIN_PASSWORD_LENGTH + " characters and at most "
                    + Passwords.MAX_BYTES + " bytes");
        }

        try {
            if (!new UserRepository(new Database(config)).create(args[0], Passwords.hash(password))) {
                fail("User " + args[0] + " already exists");
            }
        } catch (SQLException e) {
            fail("Could not save the user: " + e.getMessage());
        }
        System.out.println("Created user " + args[0]);
    }

    private static String readPassword() throws IOException {
        Console console = System.console();
        if (console != null) {
            char[] password = console.readPassword("Password: ");
            return password == null ? null : new String(password);
        }
        return new BufferedReader(new InputStreamReader(System.in)).readLine();
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
