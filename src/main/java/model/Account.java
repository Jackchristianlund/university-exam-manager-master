package model;

/**
 * Represents an application user account.
 * Maps directly to the `account` table in the database.
 *
 * Responsibilities:
 * - Store login identity and authentication metadata
 * - Support authorization by defining a user role
 * - Provide password-related data (hash, salt, algorithm, iterations)
 * - Optionally carry an email address for admin accounts
 *
 * Notes:
 * - Immutable record; account values cannot be changed after creation
 * - Used during login, authorization checks, and account creation
 * - Passwords are not stored in plain text; only secure hash data is stored
 *
 * @author Sondre Hall Jenssen
 */
public record Account(
        int id,                 // Database-assigned primary key
        String username,        // Unique login identifier
        String role,            // Role for authorization (ADMIN, TEACHER, STUDENT)
        String email,           // Optional email for admin or future use
        byte[] passwordHash,    // PBKDF2-derived password hash
        byte[] salt,            // Salt used when hashing the password
        int iterations,         // PBKDF2 iteration count used to compute the hash
        String algo             // Hashing algorithm used (e.g., PBKDF2WithHmacSHA256)
) { }
