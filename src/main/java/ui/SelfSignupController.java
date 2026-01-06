package ui;

import auth.Passwords;
import dao.AccountDao;
import dao.StudentDao;
import dao.impl.StudentDaoJdbc;
import dao.TeacherDao;
import dao.impl.TeacherDaoJdbc;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import model.Account;
import model.Student;
import model.Teacher;


import java.sql.SQLException;
import java.util.Arrays;

/**
 * Controller for the self-signup screen.
 *
 * Responsibilities:
 * - Validate user input and create a new account
 * - Securely hash passwords (PBKDF2) with per-user salts
 * - Navigate back to the login screen after creation
 *
 * Notes:
 * - DAO performs persistence; controller handles UI flow and validation
 * - Error messages are displayed inline in the view
 *
 * @author Sondre Hall Jenssen
 */
public class SelfSignupController {

    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private ChoiceBox<String> roleChoice;
    @FXML private Label errorLabel;

    // DAOs used to persist new accounts and student rows
    private final AccountDao accountDao = new dao.impl.AccountDaoJdbc();
    private final StudentDao studentDao = new StudentDaoJdbc();
    private final TeacherDao teacherDao = new TeacherDaoJdbc();

    /**
     * Initializes the self-signup view on load.
     * Clears any previous error message and sets default role.
     */
    @FXML
    public void initialize() {
        errorLabel.setText("");
        // Self-signup is only for students and teachers
        roleChoice.setItems(FXCollections.observableArrayList("STUDENT", "TEACHER"));
        roleChoice.getSelectionModel().select("STUDENT");
    }

    /**
     * Handles the "Create Account" action.
     *
     * Flow:
     * 1) Validate username, password, and role
     * 2) Generate salt and hash the password (PBKDF2)
     * 3) Insert the new account into the database
     * 4) Inform the user and return to the login screen
     */
    @FXML
    public void handleCreate() {
        String firstName = safe(firstNameField.getText());
        String lastName  = safe(lastNameField.getText());
        String email     = safe(emailField.getText());
        String role      = roleChoice.getValue();

        char[] pass     = passwordField.getText().toCharArray();
        char[] confirm  = confirmPasswordField.getText().toCharArray();

        // Basic validation
        if (firstName.isBlank() || lastName.isBlank() || email.isBlank()) {
            error("First name, last name, and email are required.");
            return;
        }
        if (!isValidName(firstName) || !isValidName(lastName)) {
            error("Names must start with a letter and contain no digits.");
            return;
        }
        if (!isValidEmail(email)) {
            error("Enter a valid email (e.g., name@example.com).");
            return;
        }
        if (role == null || (!"STUDENT".equals(role) && !"TEACHER".equals(role))) {
            error("Please choose a valid role.");
            return;
        }
        if (pass.length == 0 || confirm.length == 0) {
            error("Password and confirmation are required.");
            return;
        }
        if (!Arrays.equals(pass, confirm)) {
            error("Passwords do not match.");
            return;
        }
        if (!isStrongEnough(passwordField.getText())) {
            error("Password must be 8+ chars with upper, lower, and digit.");
            return;
        }

        //Account creation
        try {
            // Normalize names so they always start with an uppercase letter
            String normalizedFirst = normalizeName(firstName);
            String normalizedLast  = normalizeName(lastName);

            // Generate a unique username based on normalized names
            String username = generateUniqueUsername(normalizedFirst, normalizedLast);

            byte[] salt = Passwords.newSalt();
            byte[] hash = Passwords.hash(pass, salt, Passwords.DEFAULT_ITERATIONS);
            Arrays.fill(pass, '\0');
            Arrays.fill(confirm, '\0');

            Account toCreate = new Account(
                    0,
                    username,
                    role,
                    null,
                    hash,
                    salt,
                    Passwords.DEFAULT_ITERATIONS,
                    Passwords.ALGO
            );

            Account created = accountDao.insert(toCreate);

            if (created == null || created.id() <= 0) {
                error("Failed to create account.");
                return;
            }

            // For now, self-signup creates either a student or teacher profile
            if("STUDENT".equals(role)) {
                model.Student s = new model.Student(0, created.id(), normalizedFirst, normalizedLast, email.trim());
                int newId = studentDao.insert(s);
                if (newId <= 0) {
                    error("Failed to create student profile.");
                    return;
                }
            } else if ("TEACHER".equals(role)) {
				// Self-signup teachers get a generic department; admin can refine later.
				String defaultDept = "General";
				Teacher t = new Teacher(0, created.id(), normalizedFirst, normalizedLast, defaultDept, email.trim());
				int newId = teacherDao.insert(t);
				if (newId <= 0) {
					error("Failed to create teacher profile.");
					return;
				}
            }
            
                Alert info = new Alert(Alert.AlertType.INFORMATION);
                info.setTitle("Account created");
                info.setHeaderText("Your account has been created");

                String text = "Your username is: " + created.username();
                TextArea area = new TextArea(text);
                area.setEditable(false);
                area.setWrapText(true);
                area.setPrefColumnCount(30);
                area.setPrefRowCount(2);

                info.getDialogPane().setContent(area);
                info.showAndWait();
            goLogin();

        } catch (SQLException dup) {
            error("Username or email already exists.");
        } catch (Exception e) {
            error("Failed to create account: " + e.getMessage());
        } finally {
            Arrays.fill(pass, '\0');
            Arrays.fill(confirm, '\0');
        }
    }

    /**
     * Handles the "Back" action.
     * Returns the user to the login screen.
     */
    @FXML
    public void handleBackToLogin() {
        goLogin();
    }

    /**
     * Navigates back to the login UI.
     * Loads LoginView.fxml and replaces the current window content.
     */
    private void goLogin() {
        try {
            Stage stage = (Stage) firstNameField.getScene().getWindow();
            Parent root = FXMLLoader.load(getClass().getResource("/ui/LoginView.fxml"));
            stage.setTitle("University Exam Manager - Login");
            stage.setScene(new Scene(root, 420, 260));
            stage.show();
        } catch (Exception e) {
            error("Navigation failed: " + e.getMessage());
        }
    }

    /**
     * Displays an error message in the UI.
     *
     * @param msg - text to show in the error label
     */
    private void error(String msg) {
        errorLabel.setText(msg);
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean isValidEmail(String s) {
        if (s == null || s.isBlank()) return false;
        return s.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }

    private static boolean isValidName(String s) {
        if (s == null) return false;
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return false;
        if (!trimmed.matches("[A-Za-z\\s-]+")) return false;
        return true;
    }

    private static boolean isStrongEnough(String password) {
        if (password == null || password.length() < 8) return false;
        boolean hasUpper = false, hasLower = false, hasDigit = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c)) hasDigit = true;
        }
        return hasUpper && hasLower && hasDigit;
    }

    /**
     * Generates a username of the form ffll1234 based on first/last name
     * and a 4-digit random suffix. Ensures uniqueness by checking AccountDao.
     */
    private String generateUniqueUsername(String firstName, String lastName) throws Exception {
        String base = (safePart(firstName) + safePart(lastName)).toLowerCase();
        if (base.isEmpty()) {
            base = "user";
        }

        java.security.SecureRandom rnd = new java.security.SecureRandom();

        while (true) {
            int digits = rnd.nextInt(10_000);
            String suffix = String.format("%04d", digits);
            String candidate = base + suffix;
            if (accountDao.findByUsername(candidate) == null) {
                return candidate;
            }
        }
    }

    private static String safePart(String name) {
        if (name == null) return "";
        String trimmed = name.trim();
        if (trimmed.length() >= 2) {
            return trimmed.substring(0, 2);
        }
        return trimmed;
    }

    /**
     * Normalizes a name so that the first character is uppercase.
     * Digits are already filtered out by validation.
     */
    private static String normalizeName(String s) {
        if (s == null) return "";
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return "";
        return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
    }
}
