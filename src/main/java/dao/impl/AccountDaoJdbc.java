/**
 * JDBC implementation of the AccountDao interface.
 *
 * Responsibilities:
 * - Execute SQL queries on the `account` table
 * - Retrieve account data by username
 * - Insert new account records and return them with generated IDs
 *
 * Notes:
 * - Uses prepared statements to prevent SQL injection
 * - Returns null when no matching account exists
 * - Mapping to Account objects is centralized in map(ResultSet)
 *
 * @author Sondre Hall Jenssen
 */
package dao.impl;

import dao.AccountDao;
import db.Db;
import model.Account;

import java.sql.*;


public class AccountDaoJdbc implements AccountDao {

        // Query: find account record by unique username
        private static final String SELECT_BY_USERNAME = """
            SELECT id, username, role, email, password_hash, salt, iterations, algo
            FROM account
            WHERE username = ?
            """;

    // Query: find account by primary key id
    private static final String SELECT_BY_ID = """
            SELECT id, username, role, email, password_hash, salt, iterations, algo
            FROM account
            WHERE id = ?
            """;

    // Insert: create new account entry, DB generates primary key (id)
    private static final String INSERT_SQL = """
            INSERT INTO account (username, role, email, password_hash, salt, iterations, algo)
            VALUES (?,?,?,?,?,?,?)
            """;

        // Update: change email and password-related fields for an existing account
        private static final String UPDATE_SQL = """
            UPDATE account
            SET email = ?, password_hash = ?, salt = ?, iterations = ?, algo = ?
            WHERE id = ?
            """;

    /**
     * Looks up an account by primary key id.
     *
     * @param id database id to search for
     * @return Account if found, or null if no match exists
     * @throws SQLException if the query or connection fails
     */
    @Override
    public Account findById(int id) throws SQLException {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SELECT_BY_ID)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * Looks up an account by username.
     * Typically used during login to retrieve stored credential data.
     *
     * @param username username to search for in the database
     * @return Account if found, or null if no match exists
     * @throws SQLException if the query or connection fails
     */
    @Override
    public Account findByUsername(String username) throws SQLException {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SELECT_BY_USERNAME)) {

            ps.setString(1, username);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * Inserts a new account into the database.
     * Called during account creation after password hashing and salting.
     *
     * Steps:
     * 1) Open connection
     * 2) Bind account fields to prepared statement
     * 3) Execute insert and verify one row affected
     * 4) Retrieve generated primary key (id)
     * 5) Return new Account object containing the generated id
     *
     * @param account - account data to be saved
     * @return - Account with database-generated id included
     * @throws SQLException - if insert fails or no id is returned
     */
    @Override
    public Account insert(Account account) throws SQLException {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, account.username());
            ps.setString(2, account.role());
            ps.setString(3, account.email());
            ps.setBytes(4, account.passwordHash());
            ps.setBytes(5, account.salt());
            ps.setInt(6, account.iterations());
            ps.setString(7, account.algo());

            int affected = ps.executeUpdate();
            if (affected != 1) {
                throw new SQLException("Insert account failed, rows=" + affected);
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Insert succeeded but no generated key returned");
                }

                int id = keys.getInt(1);
                return new Account(
                    id,
                    account.username(),
                    account.role(),
                    account.email(),
                    account.passwordHash(),
                    account.salt(),
                    account.iterations(),
                    account.algo()
                );
            }
        }
    }

    /**
     * Updates only the password-related fields of an existing account.
     * Username and role remain unchanged.
     */
    @Override
    public boolean update(Account account) throws SQLException {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(UPDATE_SQL)) {

            ps.setString(1, account.email());
            ps.setBytes(2, account.passwordHash());
            ps.setBytes(3, account.salt());
            ps.setInt(4, account.iterations());
            ps.setString(5, account.algo());
            ps.setInt(6, account.id());

            int affected = ps.executeUpdate();
            return affected == 1;
        }
    }

    /**
     * Converts the current row of a ResultSet into an Account object.
     * Centralizes object mapping to keep SQL logic clean and consistent.
     *
     * @param rs - ResultSet positioned at the desired row
     * @return - populated Account based on ResultSet data
     * @throws SQLException - if any field cannot be read
     */
    private Account map(ResultSet rs) throws SQLException {
        return new Account(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("role"),
                rs.getString("email"),
                rs.getBytes("password_hash"),
                rs.getBytes("salt"),
                rs.getInt("iterations"),
                rs.getString("algo")
        );
    }
}
