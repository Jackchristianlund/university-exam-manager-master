package auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;

/**
 * Security utility class for password hashing and comparison.
 *
 * Provides:
 * - Generation of a secure random salt
 * - PBKDF2-HMAC-SHA256 hashing with configurable iterations
 * - Constant-time hash comparison to mitigate timing attacks
 *
 * Used by login and account-creation flows to ensure passwords are never
 * stored or compared in plain text. All operations are static; construction
 * is intentionally disabled.
 *
 * @author Sondre Hall Jenssen
 */
public final class Passwords {

  // Security parameters: salt size (bytes), hash size (bits), default iterations
  public static final int SALT_BYTES = 16, HASH_BITS = 256, DEFAULT_ITERATIONS = 65536;
  // Name of the cryptographic algorithm used for password hashing
  public static final String ALGO = "PBKDF2WithHmacSHA256";

  /**
   * Generates a new cryptographically secure random salt.
   *
   * @return - random salt bytes
   */
  public static byte[] newSalt() {
    byte[] s = new byte[SALT_BYTES];
    new SecureRandom().nextBytes(s);
    return s;
  }

  /**
   * Hashes a password using PBKDF2-HMAC-SHA256.
   *
   * Steps:
   * 1) Create a PBKDF2 key specification with the given parameters
   * 2) Derive the hash bytes using the configured algorithm
   * 3) Clear the plaintext password from memory immediately after use
   *
   * @param pass - plaintext password characters
   * @param salt - random salt value used in the PBKDF2 function
   * @param it   - iteration count (higher = more secure, slower)
   * @return - derived hash bytes representing the password hash
   * @throws Exception - if the cryptographic algorithm is unavailable
   */
  public static byte[] hash(char[] pass, byte[] salt, int it) throws Exception {
    // Define PBKDF2 key spec; length in bits
    PBEKeySpec spec = new PBEKeySpec(pass, salt, it, HASH_BITS);
    try {
      // Generate derived key (hash) bytes and return
      return SecretKeyFactory.getInstance(ALGO).generateSecret(spec).getEncoded();
    } finally {
      // Ensure plaintext password chars are cleared from memory
      spec.clearPassword();
    }
  }

  /**
   * Compares two byte arrays in constant time to prevent timing attacks.
   *
   * @param a - first byte array
   * @param b - second byte array
   * @return - true if arrays are identical, false otherwise
   */
  public static boolean constantTimeEquals(byte[] a, byte[] b) {
    if (a == null || b == null || a.length != b.length) return false;
    int r = 0;
    for (int i = 0; i < a.length; i++) r |= a[i] ^ b[i];
    return r == 0;
  }

  // Private constructor prevents creating instances of this utility class
  private Passwords() {}
}