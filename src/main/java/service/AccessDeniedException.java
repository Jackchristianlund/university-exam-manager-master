package service;

/**
 * Exception indicating that a user attempted to access a restricted operation.
 *
 * Responsibilities:
 * - Signal authorization failures within the application
 * - Provide a clear and simple mechanism for access control checks
 *
 * Notes:
 * - Extends RuntimeException to avoid cluttering method signatures
 * - Controllers or services can catch this and display a user-friendly message
 * - Used when enforcing role-based access in the service or controller layer
 *
 * @author Sondre Hall Jenssen
 */
public class AccessDeniedException extends RuntimeException {

    /**
     * Creates a new access-denied exception with a descriptive message.
     *
     * @param message - explanation of the access restriction
     */
    public AccessDeniedException(String message) {
        super(message);
    }
}
