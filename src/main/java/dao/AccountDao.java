package dao;

import model.Account;
import java.sql.SQLException;

/**
 * Data Access Object (DAO) interface for account persistence operations.
 *
 * Responsibilities:
 * - Define methods for retrieving and storing Account records
 * - Serve as an abstraction layer between application logic and database access
 *
 * Notes:
 * - Implementations contain the actual SQL (e.g., AccountDaoJdbc)
 * - Controllers and services depend on this interface, not the implementation
 *
 * @author Sondre Hall Jenssen
 */
public interface AccountDao {

    /**
     * Retrieves an account by its database id.
     *
     * @param id - primary key of the account
     * @return - Account if found, or null if no match exists
     * @throws SQLException - if the database query fails
     */
    Account findById(int id) throws SQLException;

    /**
     * Retrieves an account by its username.
     * Typically used during login to determine whether a user exists
     * and to fetch stored credential data.
     *
     * @param username - username to search for in the database
     * @return - Account if found, or null if no match exists
     * @throws SQLException - if the database query fails
     */
    Account findByUsername(String username) throws SQLException;

    /**
     * Inserts a new account into the database.
     * Called during user account creation after password hashing and salting.
     *
     * @param account - Account object containing new user data
     * @return - Account with database generated id assigned
     * @throws SQLException - if the insert fails or the database cannot generate an id
     */
    Account insert(Account account) throws SQLException;

    /**
     * Updates an existing account's password-related fields.
     * Other properties such as username and role are kept unchanged.
     *
     * @param account - Account containing the id and new password data
     * @return - true if one row was updated, false otherwise
     * @throws SQLException - if the update fails
     */
    boolean update(Account account) throws SQLException;
}
