package service;

import auth.Session;
import model.Account;

/**
 * Authorization helper for enforcing access rules.
 *
 * Responsibilities:
 * - Retrieve the current authenticated user from the session
 * - Verify login status and role permissions
 * - Provide reusable security checks for service-layer methods
 *
 * Notes:
 * - Throws AccessDeniedException for unauthorized access attempts
 * - Centralizes role checks, keeping controllers and DAOs clean
 * - Supports role-based access (e.g., ADMIN)
 *
 * @author Sondre Hall Jenssen
 */
public final class AuthorizationService {

    /**
     * Ensures there is a logged-in user.
     * If no user is authenticated, an exception is thrown.
     *
     * @return - Account of the currently logged-in user
     * @throws AccessDeniedException - if no user session exists
     */
    public Account requireLoggedIn() {
        Account acc = Session.getCurrentAccount();
        if (acc == null) {
            throw new AccessDeniedException("You must be logged in to use this feature.");
        }
        return acc;
    }

    /**
     * Determines whether the current user has ADMIN privileges.
     *
     * @return - true if the current user role is ADMIN, otherwise false
     */
    public boolean isAdmin() {
        Account acc = Session.getCurrentAccount();
        return acc != null && "ADMIN".equalsIgnoreCase(acc.role());
    }

    /**
     * Ensures the current user has ADMIN privileges.
     * Used before performing administrator-only actions.
     *
     * @throws AccessDeniedException - if the current user is not an admin
     */
    public void requireAdmin() {
        if (!isAdmin()) {
            throw new AccessDeniedException("Only admins can access this feature.");
        }
    }
}
