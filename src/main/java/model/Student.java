package model;

/**
 * Represents a student in the system.
 * Maps directly to the `student` table in the database.
 *
 * Responsibilities:
 * - Store basic student profile information
 * - Provide a simple read-only model for displaying students in the UI
 *
 * Notes:
 * - Immutable record; values cannot be modified after creation
 * - Additional fields can be added later if the UI expands
 *
 * @author Sondre Hall Jenssen
 */
public record Student(
    int id,            // Database-assigned primary key
    int accountId,     // Linked account id (0 or negative if none)
    String firstName,  // Student given name
    String lastName,   // Student family name
    String email       // Student email address for display/lookup
) {

    /**
     * Computes the student's full name for display.
     * Handles null values safely and avoids trailing spaces.
     *
     * @return - full name in "First Last" format (or whichever parts exist)
     */
    public String fullName() {
        String fn = firstName == null ? "" : firstName;
        String ln = lastName == null ? "" : lastName;
        String space = (fn.isEmpty() || ln.isEmpty()) ? "" : " ";
        return fn + space + ln;
    }
}
