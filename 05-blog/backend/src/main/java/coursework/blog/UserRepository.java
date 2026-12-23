package coursework.blog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

class UserRepository {
    private final Database database;

    UserRepository(Database database) {
        this.database = database;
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
