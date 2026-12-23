package coursework.blog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;

class UserRepository {
    static final String USERNAME_RULE = "1 to 32 letters, digits, dots, dashes or underscores";
    private static final Pattern USERNAME = Pattern.compile("[\\p{L}\\p{N}._-]{1,32}");

    private final Database database;

    UserRepository(Database database) {
        this.database = database;
    }

    static boolean isValidUsername(String username) {
        return USERNAME.matcher(username).matches();
    }

    /** Returns the user's password hash, or null if there is no such user. */
    String findPasswordHash(String username) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement statement =
                     connection.prepareStatement("SELECT password_hash FROM users WHERE username = ?")) {
            statement.setString(1, username);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? row.getString("password_hash") : null;
            }
        }
    }

    /** Adds a user. Returns false if the username is already taken. */
    boolean create(String username, String passwordHash) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO users (username, password_hash) VALUES (?, ?) ON CONFLICT DO NOTHING")) {
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            return statement.executeUpdate() == 1;
        }
    }
}
