package ui;

import auth.Passwords;
import auth.Session;
import dao.AccountDao;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import model.Account;
import util.Log;

import java.util.Arrays;

/**
 * Controller for the login screen.
 *
 * Responsibilities:
 * - Validate input and attempt user authentication
 * - Perform secure password verification (PBKDF2 + constant-time compare)
 * - Route successfully authenticated users to the main menu
 * - Provide navigation to the self-signup view
 *
 * Notes:
 * - UI state (labels/fields) is managed via @FXML-injected controls
 * - Database access occurs through the AccountDao
 *
 * @author Sondre Hall Jenssen
 */
public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    // DAO used to look up accounts by username
    private final AccountDao accountDao = new dao.impl.AccountDaoJdbc();

    /**
     * Initializes the login view when it is loaded.
     * Clears any previous error message.
     */
    @FXML
    public void initialize() {
        errorLabel.setText("");
    }

    /**
     * Attempts to authenticate the user and open the main menu if successful.
     *
     * Flow:
     * 1) Validate inputs
     * 2) Fetch account by username
     * 3) Hash the provided password with the stored salt/iterations
     * 4) Constant-time compare with stored hash
     * 5) Store authenticated user in Session
     * 6) Navigate to Main Menu
     */
    @FXML
    public void handleLogin() {
        String username = usernameField.getText().trim();
        char[] pass = passwordField.getText().toCharArray();

        // Step 1: Basic input validation before touching the database
        if (username.isEmpty() || pass.length == 0) {
            error("Please enter username and password.");
            return;
        }

        try {
            // Step 2: Look up the account by username
            Account u = accountDao.findByUsername(username);
            if (u == null) {
                Arrays.fill(pass, '\0');
                Log.audit(username, "LOGIN", "FAILED", "Invalid username");
                error("Invalid username or password.");
                return;
            }

            // Step 3: Recompute the password hash using the stored salt and iterations
            byte[] recomputed = Passwords.hash(pass, u.salt(), u.iterations());
            Arrays.fill(pass, '\0');

            // Step 4: Constant-time compare of recomputed hash vs stored hash
            if (!Passwords.constantTimeEquals(recomputed, u.passwordHash())) {
                Log.audit(username, "LOGIN", "FAILED", "Invalid password");
                error("Invalid username or password.");
                return;
            }

            // Step 5: Success - store the authenticated account in the session
            Session.setCurrentAccount(u);
            String actorUsername = u.username();
            String auditUsername = Log.buildActorLabel(actorUsername);
            Log.audit(auditUsername, "LOGIN", "SUCCESS", "User logged in successfully");

            // Step 6: Navigate to the Main Menu view
            Stage stage = (Stage) usernameField.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("/ui/MainMenu.fxml"));
            stage.setTitle("University Exam Manager - Main Menu");
            // Use a wider scene for the main menu so navigation labels are not truncated
            stage.setScene(new Scene(root, 1080, 600));
            stage.show();

        } catch (Exception e) {
            // For beginner development: print stack trace for troubleshooting
            e.printStackTrace();
            Log.error("Login exception for user " + username + ": " + e.getMessage());
            error("Login failed: " + e.getMessage());
        }
    }

    /**
     * Opens the self-signup screen to allow users to create a new account.
     */
    @FXML
    public void handleOpenSignup() {
        try {

            Stage stage = (Stage) usernameField.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("/ui/SelfSignupView.fxml"));
            stage.setTitle("University Exam Manager - Create Account");
            stage.setScene(new Scene(root, 520, 260));
            stage.show();
        } catch (Exception e) {
            Log.error("Failed to open signup view: " + e.getMessage());
            error("Failed to open sign-up: " + e.getMessage());
        }
    }

    /**
     * Shows an error message in the UI label.
     *
     * @param msg - human-readable error text
     */
    private void error(String msg) {
        errorLabel.setText(msg);
    }
}
