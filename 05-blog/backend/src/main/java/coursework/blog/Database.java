package coursework.blog;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Opens connections to the PostgreSQL database. */
class Database {
    private final Config config;

    Database(Config config) {
        this.config = config;
    }

    Connection connect() throws SQLException {
        return DriverManager.getConnection(config.databaseUrl(), config.databaseUser(), config.databasePassword());
    }
}
