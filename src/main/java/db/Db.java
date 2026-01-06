package db;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Database utility class for creating JDBC connections.
 *
 * Responsibilities:
 * - Load database configuration from application.properties on startup
 * - Provide a method to obtain new database connections when needed
 *
 * Notes:
 * - Configuration is read once in a static initializer (runs when class loads)
 * - Connections are created on demand using DriverManager
 * - Calling code must close connections after use
 * - Class is static-only and cannot be instantiated
 *
 * @author Sondre Hall Jenssen
 */
public final class Db {

    // Database connection settings loaded once at class initialization
    private static final String URL, USER, PASS;

    /**
     * Static initializer that loads database configuration settings
     * (URL, username, and password) from application.properties.
     * Runs automatically when the class is loaded.
     *
     * @throws RuntimeException - if configuration cannot be loaded
     */
    static {
        try (InputStream in =
                     Db.class.getClassLoader().getResourceAsStream("application.properties")) {

            if (in == null) {
                throw new RuntimeException("Missing application.properties in classpath");
            }

            Properties p = new Properties();
            p.load(in);

            URL = p.getProperty("db.url");
            USER = p.getProperty("db.user");
            PASS = p.getProperty("db.pass");

        } catch (Exception e) {
            throw new RuntimeException("Failed to load DB configuration", e);
        }
    }

    /**
     * Creates and returns a new JDBC database connection.
     * Caller is responsible for closing the connection.
     *
     * @return - new JDBC Connection
     * @throws SQLException - if the database connection cannot be established
     */
    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }

    // Private constructor prevents instantiation (static-only utility class)
    private Db() {}
}
