package ui;

import auth.Session;
import dao.AccountDao;
import dao.impl.AccountDaoJdbc;
import service.StudentOrTeacherEmailUpdater;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import model.Account;
import auth.Passwords;
import util.Dialogs;

import java.io.IOException;

/**
 * MainMenuController – top-level navigation shell shown after login.
 *
 * Responsibilities:
 * • Show top navigation and current user in the header.
 * • Swap only the center content when clicking navigation buttons.
 * • Delegate feature pages to dedicated FXML + Controller pairs
 *   (e.g., StudentsView.fxml + StudentsController).
 *
 * Design notes:
 * • Keeps the controller small and focused on navigation and session state.
 * • Feature-specific logic (tables, search, paging, sorting, CRUD) lives
 *   inside each feature controller (e.g., StudentsController).
 * • Uses JavaFX default 3-state sorting — implemented by the feature page.
 *
 * Future pages:
 * • Teachers, Courses, Exams should follow the same pattern:
 *   a dedicated FXML (for example ui/teachers/TeachersView.fxml)
 *   paired with a matching controller class.
 *
 * @author Sondre Hall Jenssen
 * @author Paulina Praska
 */
public class MainMenuController {

    // --- Top navigation + center host (wired in MainMenuView.fxml) ---
    @FXML private Button btnDashboard;
    @FXML private Button btnTeachers;
    @FXML private Button btnStudents;
    @FXML private Button btnCourses;
    @FXML private Button btnRooms;
    @FXML private Button btnExams;
    @FXML private Button btnStatistics;
    @FXML private Button btnEnterGrades;
    @FXML private Button btnMyCourses;
    @FXML private Button btnExamRegistration;
    @FXML private Button userInfoButton;
    @FXML private StackPane contentArea;

    // --- Session snapshot for header ---
    private String role = "-";
    private String username = "-";

    // =========================================================
    // Lifecycle
    // =========================================================
    @FXML
    private void initialize() {
        var account = Session.getCurrentAccount();
        if (account == null) { goLogin(); return; }

        try { username = account.username() == null ? "-" : account.username(); } catch (Exception ignored) {}
        try { role     = account.role()     == null ? "-" : account.role();     } catch (Exception ignored) {}

        if (userInfoButton != null) {
            userInfoButton.setText(username + " (" + role + ")");
        }
        configureNavigationByRole();
        showDashboard();
    }

    @FXML
    private void handleProfile() {
        var account = Session.getCurrentAccount();
        if (account == null) {
            Dialogs.info("Not logged in", "No active user session. Please log in again.");
            goLogin();
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Profile settings");
        dialog.setHeaderText("Update your email and/or password");

        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);

        TextField emailField = new TextField();
        TextField emailRepeatField = new TextField();
        PasswordField currentPasswordField = new PasswordField();
        PasswordField newPasswordField = new PasswordField();
        PasswordField newPasswordRepeatField = new PasswordField();

        emailField.setPromptText("New email");
        emailRepeatField.setPromptText("Repeat new email");
        currentPasswordField.setPromptText("Current password (required for changes)");
        newPasswordField.setPromptText("New password");
        newPasswordRepeatField.setPromptText("Repeat new password");

        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: red;");

        int row = 0;
        grid.add(new Label("Change email (optional):"), 0, row++, 2, 1);
        grid.add(new Label("New email:"), 0, row);
        grid.add(emailField, 1, row++);
        grid.add(new Label("Repeat email:"), 0, row);
        grid.add(emailRepeatField, 1, row++);

        grid.add(new Label("Change password (optional):"), 0, row++, 2, 1);
        grid.add(new Label("New password:"), 0, row);
        grid.add(newPasswordField, 1, row++);
        grid.add(new Label("Repeat password:"), 0, row);
        grid.add(newPasswordRepeatField, 1, row++);

        grid.add(new Label("Current password (required for any changes):"), 0, row++, 2, 1);
        grid.add(currentPasswordField, 0, row, 2, 1);
        row++;

        grid.add(errorLabel, 0, row, 2, 1);

        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            errorLabel.setText("");

            String newEmail = emailField.getText().trim();
            String newEmailRepeat = emailRepeatField.getText().trim();
            String newPass = newPasswordField.getText();
            String newPassRepeat = newPasswordRepeatField.getText();
            String currentPass = currentPasswordField.getText();

            boolean wantsEmailChange = !newEmail.isEmpty() || !newEmailRepeat.isEmpty();
            boolean wantsPasswordChange = !newPass.isEmpty() || !newPassRepeat.isEmpty();

            if (!wantsEmailChange && !wantsPasswordChange) {
                // Nothing to change; allow dialog to close without validation.
                return;
            }

            if (currentPass.isEmpty()) {
                errorLabel.setText("Current password is required to apply changes.");
                event.consume();
                return;
            }

            if (wantsEmailChange) {
                if (newEmail.isEmpty() || newEmailRepeat.isEmpty()) {
                    errorLabel.setText("Both email fields must be filled to change email.");
                    event.consume();
                    return;
                }
                if (!newEmail.equalsIgnoreCase(newEmailRepeat)) {
                    errorLabel.setText("Email fields do not match.");
                    event.consume();
                    return;
                }
                if (!newEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                    errorLabel.setText("Please enter a valid email address.");
                    event.consume();
                    return;
                }
            }

            if (wantsPasswordChange) {
                if (newPass.isEmpty() || newPassRepeat.isEmpty()) {
                    errorLabel.setText("Both password fields must be filled to change password.");
                    event.consume();
                    return;
                }
                if (!newPass.equals(newPassRepeat)) {
                    errorLabel.setText("New passwords do not match.");
                    event.consume();
                    return;
                }
                if (newPass.length() < 6) {
                    errorLabel.setText("Password should be at least 6 characters long.");
                    event.consume();
                    return;
                }
            }

            try {
                AccountDao accountDao = new AccountDaoJdbc();
                Account dbAccount = accountDao.findById(account.id());
                if (dbAccount == null) {
                    errorLabel.setText("Could not load your account from the database.");
                    event.consume();
                    return;
                }

                byte[] storedHash = dbAccount.passwordHash();
                byte[] storedSalt = dbAccount.salt();
                int iterations = dbAccount.iterations();

                char[] passChars = currentPass.toCharArray();
                byte[] enteredHash;
                try {
                    enteredHash = Passwords.hash(passChars, storedSalt, iterations);
                } finally {
                    java.util.Arrays.fill(passChars, '\0');
                }

                if (!auth.Passwords.constantTimeEquals(storedHash, enteredHash)) {
                    errorLabel.setText("Current password is incorrect.");
                    event.consume();
                    return;
                }

                boolean changedSomething = false;

                // Apply email change
                if (wantsEmailChange) {
                    StudentOrTeacherEmailUpdater.updateEmailForCurrentUser(newEmail);
                    changedSomething = true;
                }

                // Apply password change
                if (wantsPasswordChange) {
                    char[] newPassChars = newPass.toCharArray();
                    byte[] newSalt = Passwords.newSalt();
                    byte[] newHash;
                    try {
                        newHash = Passwords.hash(newPassChars, newSalt, Passwords.DEFAULT_ITERATIONS);
                    } finally {
                        java.util.Arrays.fill(newPassChars, '\0');
                    }

                    Account updated = new Account(
                        dbAccount.id(),
                        dbAccount.username(),
                        dbAccount.role(),
                        dbAccount.email(),
                        newHash,
                        newSalt,
                        Passwords.DEFAULT_ITERATIONS,
                        Passwords.ALGO
                    );

                    boolean ok = accountDao.update(updated);
                    if (!ok) {
                        errorLabel.setText("Could not update password in the database.");
                        event.consume();
                        return;
                    }
                    changedSomething = true;
                }

                if (!changedSomething) {
                    // Should not really happen because of earlier checks, but keep it safe.
                    errorLabel.setText("No changes to apply.");
                    event.consume();
                    return;
                }

                Dialogs.info("Profile updated", "Your profile changes have been saved.");
            } catch (Exception ex) {
                errorLabel.setText("An unexpected error occurred while updating your profile.");
                ex.printStackTrace();
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    // =========================================================
    // Navigation actions
    // =========================================================
    @FXML private void showDashboard() {
        setCenterPlaceholder("Dashboard", "Welcome, " + username + ". This is your dashboard.");
    }

    @FXML private void showTeachers() {
        requireAdminOrShowRestricted(() -> {
            // Load dedicated Teachers view (FXML + controller handles all table logic)
            loadCenterView("/ui/admins/TeachersView.fxml",
                    "Could not load the Teachers page (FXML not found or invalid).");
        });
    }
    @FXML private void showStudents() {
        requireAdminOrShowRestricted(() -> {
            // Load dedicated Students view (FXML + controller handles all table logic)
            loadCenterView("/ui/students/StudentsView.fxml",
                    "Could not load the Students page (FXML not found or invalid).");
        });
    }

    @FXML private void showCourses() {
        requireAdminOrShowRestricted(() -> {
            //Load dedicated Courses view (FXML + controller handles all table logic)
        	loadCenterView("/ui/courses/CoursesView.fxml",
        			"Could not load the Courses page (FXML not found or invalid).");
        	
        });
    }

    @FXML private void showRooms() {
        requireAdminOrShowRestricted(() -> {
            // Load dedicated Rooms view (FXML + controller handles all table logic)
            loadCenterView("/ui/rooms/RoomsView.fxml",
                    "Could not load the Rooms page (FXML not found or invalid).");
        });
    }

    @FXML private void showExams() {
        requireAdminOrShowRestricted(() -> {
            // Load dedicated Exams view (FXML + controller handles all table logic)
            loadCenterView("/ui/exams/ExamsView.fxml",
                    "Could not load the Exams page (FXML not found or invalid).");
        });
    }
    
    @FXML private void showStatistics() {
        loadCenterView("/ui/components/StatisticsView.fxml",
                "Could not load the Statistics page.");
    }

    @FXML private void showEnterGrades() {
        if (isTeacher()) {
            loadCenterView("/ui/teachers/EnterGradesView.fxml",
                    "Could not load the Enter Grades page.");
        } else {
            setCenterPlaceholder("Access denied", "Only teachers can access this page.");
        }
    }
    
    @FXML private void showMyCourses() {
        if (isStudent()) {
            loadCenterView("/ui/teachers/MyCoursesView.fxml",
                    "Could not load the My Courses page.");
        } else {
            setCenterPlaceholder("Access denied", "Only students can access this page.");
        }
    }
    
    @FXML private void showExamRegistration() {
        if (isStudent()) {
            loadCenterView("/ui/students/ExamRegistrationView.fxml",
                    "Could not load the Exam Registration page.");
        } else {
            setCenterPlaceholder("Access denied", "Only students can access this page.");
        }
    }

    @FXML private void handleLogout() {
        Session.setCurrentAccount(null);
        goLogin();
    }

    // =========================================================
    // Center helpers
    // =========================================================
    private void setCenterPlaceholder(String title, String description) {
        Label titleLbl = new Label(title);
        titleLbl.setFont(Font.font(22));
        Label descLbl = new Label(description);
        descLbl.setWrapText(true);
        VBox box = new VBox(8, titleLbl, descLbl);
        contentArea.getChildren().setAll(box);
    }

    private void loadCenterView(String fxmlPath, String errorMessage) {
        try {
            Parent view = FXMLLoader.load(getClass().getResource(fxmlPath));
            contentArea.getChildren().setAll(view);
        } catch (IOException | NullPointerException ex) {
            Dialogs.error("Error", errorMessage);
            ex.printStackTrace();
            // Fall back to a simple placeholder so the app stays usable
            setCenterPlaceholder("Error", errorMessage);
        }
    }

    // =========================================================
    // Role & visibility helpers
    // =========================================================
    private void requireAdminOrShowRestricted(Runnable action) {
        if (isAdmin()) action.run();
        else setCenterPlaceholder("Access denied", "You do not have permission to view this page.");
    }

    private void configureNavigationByRole() {
        if (isAdmin()) {
            // Admin sees: Teachers, Students, Courses, Rooms, Exams
            setNodeVisibleManaged(btnTeachers, true);
            setNodeVisibleManaged(btnStudents, true);
            setNodeVisibleManaged(btnCourses, true);
            setNodeVisibleManaged(btnRooms, true);
            setNodeVisibleManaged(btnExams, true);
            setNodeVisibleManaged(btnStatistics, true);
            setNodeVisibleManaged(btnEnterGrades, false);
            setNodeVisibleManaged(btnMyCourses, false);
            setNodeVisibleManaged(btnExamRegistration, false);
        } else if (isTeacher()) {
            // Teacher sees: Enter Grades
            setNodeVisibleManaged(btnTeachers, false);
            setNodeVisibleManaged(btnStudents, false);
            setNodeVisibleManaged(btnCourses, false);
            setNodeVisibleManaged(btnRooms, false);
            setNodeVisibleManaged(btnExams, false);
            setNodeVisibleManaged(btnStatistics, true);
            setNodeVisibleManaged(btnEnterGrades, true);
            setNodeVisibleManaged(btnEnterGrades, true);
            setNodeVisibleManaged(btnMyCourses, false);
            setNodeVisibleManaged(btnExamRegistration, false);
        } else if (isStudent()) {
            // Student sees: My Courses, Exam Registration
            setNodeVisibleManaged(btnTeachers, false);
            setNodeVisibleManaged(btnStudents, false);
            setNodeVisibleManaged(btnCourses, false);
            setNodeVisibleManaged(btnRooms, false);
            setNodeVisibleManaged(btnExams, false);
            setNodeVisibleManaged(btnStatistics, true);
            setNodeVisibleManaged(btnEnterGrades, false);
            setNodeVisibleManaged(btnMyCourses, true);
            setNodeVisibleManaged(btnExamRegistration, true);
        } else {
            // Unknown role - hide all feature buttons
            setNodeVisibleManaged(btnTeachers, false);
            setNodeVisibleManaged(btnStudents, false);
            setNodeVisibleManaged(btnCourses, false);
            setNodeVisibleManaged(btnRooms, false);
            setNodeVisibleManaged(btnExams, false);
            setNodeVisibleManaged(btnStatistics, false);
            setNodeVisibleManaged(btnEnterGrades, false);
            setNodeVisibleManaged(btnMyCourses, false);
            setNodeVisibleManaged(btnExamRegistration, false);
        }
    }

    private void setNodeVisibleManaged(Node node, boolean show) {
        if (node == null) return;
        node.setVisible(show);
        node.setManaged(show);
    }

    private boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
    
    private boolean isTeacher() {
        return "TEACHER".equalsIgnoreCase(role);
    }
    
    private boolean isStudent() {
        return "STUDENT".equalsIgnoreCase(role);
    }

    // =========================================================
    // Scene switch (back to Login)
    // =========================================================
    private void goLogin() {
        try {
            Parent root = FXMLLoader.load(getClass().getResource("/ui/LoginView.fxml"));
            Stage stage = null;
            if (userInfoButton != null && userInfoButton.getScene() != null) {
                stage = (Stage) userInfoButton.getScene().getWindow();
            }
            if (stage != null) {
                Scene scene = userInfoButton.getScene();
                scene.setRoot(root);
                stage.setScene(scene);
            } else {
                Stage newStage = new Stage();
                newStage.setScene(new Scene(root));
                newStage.show();
            }
        } catch (IOException ex) {
            Dialogs.error("Error", "Could not load the Login screen.");
            ex.printStackTrace();
        }
    }
}
