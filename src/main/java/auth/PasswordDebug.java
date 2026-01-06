package auth;

import java.util.Base64;

/**
 * Small helper used during development to generate password hash + salt
 * values for SQL seed data.
 *
 * This class is not used by the application at runtime; it is only
 * executed manually to print Base64 strings that can be copied into
 * INSERT statements in the database setup script.
 */
public final class PasswordDebug {

    private PasswordDebug() {
        // Utility class - no instances
    }

    public static void main(String[] args) throws Exception {
        // Change this value if you want to generate a different seed password
        char[] password = "Student123!".toCharArray();

        byte[] salt = Passwords.newSalt();
        byte[] hash = Passwords.hash(password, salt, Passwords.DEFAULT_ITERATIONS);

        // Encode values as Base64 strings so they can be pasted into SQL
        String saltB64 = Base64.getEncoder().encodeToString(salt);
        String hashB64 = Base64.getEncoder().encodeToString(hash);

        System.out.println("Password: Teacher123!");
        System.out.println("Salt (Base64):   " + saltB64);
        System.out.println("Hash (Base64):   " + hashB64);
        System.out.println("Iterations:      " + Passwords.DEFAULT_ITERATIONS);
        System.out.println("Algorithm:       " + Passwords.ALGO);
    }
}
