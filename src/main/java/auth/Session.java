package auth;

import model.Account;

/**
 * In-memory session manager for the currently logged-in user.
 *
 * Responsibilities:
 * - Store the authenticated account for the lifetime of the application
 * - Provide simple login state checks (desktop application model)
 * - Clear the session on logout
 *
 * Notes:
 * - Session data exists only in memory; restarting the app clears it
 * - Only one user can be logged in at a time (single-user desktop UI)
 * - Controllers call Session.setCurrentAccount(...) after successful login
 *
 * @author Sondre Hall Jenssen
 */
public final class Session {

    // Holds the account of the authenticated user (null if none)
    private static Account currentAccount;

    /**
     * Sets the currently authenticated account.
     * Passing null logs the user out and clears the session.
     *
     * @param u - account to store as the current user, or null to log out
     */
    public static void setCurrentAccount(Account u) {
        currentAccount = u;
    }

    /**
     * Retrieves the currently authenticated account.
     *
     * @return - Account if logged in, or null if no session exists
     */
    public static Account getCurrentAccount() {
        return currentAccount;
    }

    /**
     * Determines whether a user is currently logged in.
     *
     * @return - true if a session exists, false otherwise
     */
    public static boolean isLoggedIn() {
        return currentAccount != null;
    }

    // Private constructor prevents instantiation (static-only utility class)
    private Session() {}
}
