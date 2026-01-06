package util;

import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import model.Student;
import model.Teacher;
import model.Course;
import model.Room;

import java.util.Optional;

/**
 * Dialog helpers for common UI flows.
 *
 * Responsibilities:
 * • Show info/error alerts with consistent style.
 * • Show yes/no confirmations.
 * • Provide Student-specific Add/Edit dialogs with inline validation that keeps the dialog open on invalid input.
 * • Provide a "type last name to confirm" delete confirmation.
 *
 * Notes:
 * • UI-only utilities; contains no database logic.
 * • Designed so controllers remain thin and focused on orchestration.
 *
 * @author Sondre Hall Jenssen
 */
public final class Dialogs {

    // ===============================
    // Simple Alerts
    // ===============================
    public static void info(String title, String message) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(message);
        a.showAndWait();
    }

    public static void error(String title, String message) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(message);
        a.showAndWait();
    }

    public static boolean confirm(String title, String message) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(message);
        var result = a.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    // ===============================
    // Student CRUD Dialogs
    // ===============================

    /**
     * Shows an Add Student dialog (First/Last/Email) with inline validation.
     * Returns the created Student (id=0 placeholder) or empty if cancelled.
     */
    public static Optional<Student> addStudentDialog() {
        Dialog<Student> dlg = new Dialog<>();
        dlg.setTitle("Add Student");
        dlg.setHeaderText("Enter student values and press Create");
        var pane = dlg.getDialogPane();

        Label l1 = new Label("First name:");
        Label l2 = new Label("Last name:");
        Label l3 = new Label("Email:");

        TextField t1 = new TextField();
        TextField t2 = new TextField();
        TextField t3 = new TextField();

        Label error = smallErrorLabel();

        VBox form = new VBox(8, l1, t1, l2, t2, l3, t3, error);
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        okBtn.setText("Create");
        okBtn.setDisable(true);

        Runnable validate = () -> {
            String fn = safe(t1.getText()), ln = safe(t2.getText()), em = safe(t3.getText());
            if (!isValidName(fn) || !isValidName(ln)) {
                error.setText("First and last name must not be empty and cannot contain digits.");
                okBtn.setDisable(true);
            } else if (!isValidEmail(em)) {
                error.setText("Enter a valid email (e.g., name@example.com).");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };

        t1.textProperty().addListener((o, a, b) -> validate.run());
        t2.textProperty().addListener((o, a, b) -> validate.run());
        t3.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt ->
            bt == ButtonType.OK
                ? new Student(0, 0, t1.getText().trim(), t2.getText().trim(), t3.getText().trim())
                : null
        );

        return dlg.showAndWait();
    }

    /**
     * Shows an Edit Student dialog prefilled with the given student.
     * Returns the updated Student (same id) or empty if cancelled.
     */
    public static Optional<Student> editStudentDialog(Student s) {
        Dialog<Student> dlg = new Dialog<>();
        dlg.setTitle("Edit Student");
        dlg.setHeaderText("Update student fields and press Save");
        var pane = dlg.getDialogPane();

        Label l0 = new Label("Username (read-only):");
        Label l1 = new Label("First name:");
        Label l2 = new Label("Last name:");
        Label l3 = new Label("Email:");

        TextField u = new TextField();
        u.setEditable(false);
        u.setDisable(true);

        TextField t1 = new TextField(safe(s.firstName()));
        TextField t2 = new TextField(safe(s.lastName()));
        TextField t3 = new TextField(safe(s.email()));

        Label error = smallErrorLabel();

        VBox form = new VBox(8, l0, u, l1, t1, l2, t2, l3, t3, error);
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        okBtn.setText("Save");

        Runnable validate = () -> {
            String fn = safe(t1.getText()), ln = safe(t2.getText()), em = safe(t3.getText());
            if (!isValidName(fn) || !isValidName(ln)) {
                error.setText("First and last name must not be empty and cannot contain digits.");
                okBtn.setDisable(true);
            } else if (!isValidEmail(em)) {
                error.setText("Enter a valid email (e.g., name@example.com).");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };

        t1.textProperty().addListener((o, a, b) -> validate.run());
        t2.textProperty().addListener((o, a, b) -> validate.run());
        t3.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt ->
            bt == ButtonType.OK
                ? new Student(s.id(), s.accountId(), t1.getText().trim(), t2.getText().trim(), t3.getText().trim())
                : null
        );

        return dlg.showAndWait();
    }

    /**
     * Shows a "type last name to confirm" delete dialog.
     * Returns true only when the exact last name (case-insensitive) is typed and user confirms.
     */
    public static boolean confirmDeleteByLastName(Student s) {
        Dialog<String> dlg = new Dialog<>();
        dlg.setTitle("Confirm Delete");
        dlg.setHeaderText("Type the LAST NAME to delete this student");
        var pane = dlg.getDialogPane();

        Label info = new Label(
                "You are about to delete: " + s.fullName() +
                "\nTo confirm, type the student's LAST NAME below."
        );
        TextField input = new TextField();
        input.setPromptText("Last name");

        Label error = smallErrorLabel();

        VBox form = new VBox(8, info, input, error);
        pane.setContent(form);

        ButtonType DELETE = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, DELETE);

        Button okBtn = (Button) pane.lookupButton(DELETE);
        okBtn.setDisable(true);

        String expected = safe(s.lastName());
        Runnable validate = () -> {
            String typed = safe(input.getText());
            if (typed.isEmpty()) {
                error.setText("Please type the student's last name.");
                okBtn.setDisable(true);
            } else if (!typed.equalsIgnoreCase(expected)) {
                error.setText("Last name does not match.");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };
        input.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt -> bt == DELETE ? input.getText().trim() : null);

        Optional<String> res = dlg.showAndWait();
        return res.isPresent() && res.get().equalsIgnoreCase(expected);
    }

    // ===============================
    // Small helpers
    // ===============================
    private static Label smallErrorLabel() {
        Label l = new Label();
        l.setStyle("-fx-text-fill: red; -fx-font-size: 11px;");
        return l;
    }

    private static String safe(String s) {
        return (s == null) ? "" : s;
    }

    private static boolean isValidName(String s) {
        if (s == null) return false;
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return false;
        // Forbid digits in names
        if (!trimmed.matches("[A-Za-z\\s-]+")) return false;
        return true;
    }

    private static boolean isValidEmail(String s) {
        if (s == null || s.isBlank()) return false;
        return s.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }

    // ===============================
    // Credentials dialogs
    // ===============================

    /**
     * Shows a simple information dialog with the generated username and password.
     * Used after creating a new student account or resetting a password.
     */
    public static void showCreatedCredentials(String username, String password) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Credentials");
        a.setHeaderText("Credentials generated for student");

        String text = "Username: " + username + "\nPassword: " + password;
        TextArea area = new TextArea(text);
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefColumnCount(30);
        area.setPrefRowCount(3);

        a.getDialogPane().setContent(area);
        a.showAndWait();
    }



    //teacher
    public static Optional<Teacher> addTeacherDialog() {
        Dialog<Teacher> dlg = new Dialog<>();
        dlg.setTitle("Add Teacher");
        dlg.setHeaderText("Enter teacher values and press Create");
        var pane = dlg.getDialogPane();

        Label l1 = new Label("First name:");
        Label l2 = new Label("Last name:");
        Label l3 = new Label("Email:");
        Label l4 = new Label("Department:");

        TextField t1 = new TextField();
        TextField t2 = new TextField();
        TextField t3 = new TextField();
        TextField t4 = new TextField();

        Label error = smallErrorLabel();

        VBox form = new VBox(8, l1, t1, l2, t2, l4, t4, l3, t3, error);
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        okBtn.setText("Create");
        okBtn.setDisable(true);

        Runnable validate = () -> {
            String fn = safe(t1.getText()), ln = safe(t2.getText()), em = safe(t3.getText()), dept = safe(t4.getText());
            if (!isValidName(fn) || !isValidName(ln)) {
                error.setText("First and last name must not be empty and cannot contain digits.");
                okBtn.setDisable(true);
            } else if (dept.isBlank()) {
                error.setText("Department must not be empty.");
                okBtn.setDisable(true);
            } else if (!isValidEmail(em)) {
                error.setText("Enter a valid email (e.g., name@example.com).");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };

        t1.textProperty().addListener((o, a, b) -> validate.run());
        t2.textProperty().addListener((o, a, b) -> validate.run());
        t3.textProperty().addListener((o, a, b) -> validate.run());
        t4.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt ->
            bt == ButtonType.OK
                ? new Teacher(0, 0, t1.getText().trim(), t2.getText().trim(), t4.getText().trim(), t3.getText().trim())
                : null
        );

        return dlg.showAndWait();
    }

    /**
     * Shows an Edit Student dialog prefilled with the given student.
     * Returns the updated Student (same id) or empty if cancelled.
     */
    public static Optional<Teacher> editTeacherDialog(Teacher s) {
        Dialog<Teacher> dlg = new Dialog<>();
        dlg.setTitle("Edit Teacher");
        dlg.setHeaderText("Update teacher fields and press Save");
        var pane = dlg.getDialogPane();

        Label l0 = new Label("Username (read-only):");
        Label l1 = new Label("First name:");
        Label l2 = new Label("Last name:");
        Label l3 = new Label("Email:");
        Label l4 = new Label("Department:");

        TextField u = new TextField();
        u.setEditable(false);
        u.setDisable(true);

        TextField t1 = new TextField(safe(s.firstName()));
        TextField t2 = new TextField(safe(s.lastName()));
        TextField t3 = new TextField(safe(s.email()));
        TextField t4 = new TextField(safe(s.department()));

        Label error = smallErrorLabel();

        VBox form = new VBox(8, l0, u, l1, t1, l2, t2, l4, t4, l3, t3, error);
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        okBtn.setText("Save");

        Runnable validate = () -> {
            String fn = safe(t1.getText()), ln = safe(t2.getText()), em = safe(t3.getText()), dept = safe(t4.getText());
            if (!isValidName(fn) || !isValidName(ln)) {
                error.setText("First and last name must not be empty and cannot contain digits.");
                okBtn.setDisable(true);
            } else if (dept.isBlank()) {
                error.setText("Department must not be empty.");
                okBtn.setDisable(true);
            } else if (!isValidEmail(em)) {
                error.setText("Enter a valid email (e.g., name@example.com).");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };

        t1.textProperty().addListener((o, a, b) -> validate.run());
        t2.textProperty().addListener((o, a, b) -> validate.run());
        t3.textProperty().addListener((o, a, b) -> validate.run());
        t4.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt ->
            bt == ButtonType.OK
                ? new Teacher(s.id(), s.accountId(), t1.getText().trim(), t2.getText().trim(), t4.getText().trim(), t3.getText().trim())
                : null
        );

        return dlg.showAndWait();
    }

    /**
     * Shows a "type last name to confirm" delete dialog.
     * Returns true only when the exact last name (case-insensitive) is typed and user confirms.
     */
    public static boolean confirmDeleteByLastName(Teacher s) {
        Dialog<String> dlg = new Dialog<>();
        dlg.setTitle("Confirm Delete");
        dlg.setHeaderText("Type the LAST NAME to delete this teacher");
        var pane = dlg.getDialogPane();

        Label info = new Label(
                "You are about to delete: " + s.fullName() +
                "\nTo confirm, type the teacher's LAST NAME below."
        );
        TextField input = new TextField();
        input.setPromptText("Last name");

        Label error = smallErrorLabel();

        VBox form = new VBox(8, info, input, error);
        pane.setContent(form);

        ButtonType DELETE = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, DELETE);

        Button okBtn = (Button) pane.lookupButton(DELETE);
        okBtn.setDisable(true);

        String expected = safe(s.lastName());
        Runnable validate = () -> {
            String typed = safe(input.getText());
            if (typed.isEmpty()) {
                error.setText("Please type the teacher's last name.");
                okBtn.setDisable(true);
            } else if (!typed.equalsIgnoreCase(expected)) {
                error.setText("Last name does not match.");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };
        input.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt -> bt == DELETE ? input.getText().trim() : null);

        Optional<String> res = dlg.showAndWait();
        return res.isPresent() && res.get().equalsIgnoreCase(expected);
    }

    /**
     * Shows a simple information dialog with the generated username and password.
     * Used after creating a new student account or resetting a password.
     */
    public static void showCreatedCredentialsTeacher(String username, String password) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Credentials");
        a.setHeaderText("Credentials generated for teacher");

        String text = "Username: " + username + "\nPassword: " + password;
        TextArea area = new TextArea(text);
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefColumnCount(30);
        area.setPrefRowCount(3);

        a.getDialogPane().setContent(area);
        a.showAndWait();
    }
    /**
     * Asks the admin to type the username exactly before a password reset.
     * Returns true only when the typed name matches the expected one.
     */
    public static boolean confirmUsernameForReset(String expectedUsername) {
        Dialog<String> dlg = new Dialog<>();
        dlg.setTitle("Reset password");
        dlg.setHeaderText("Type the username to confirm reset");
        var pane = dlg.getDialogPane();

        Label info = new Label(
                "You are about to reset the password for username: " + expectedUsername +
                "\nTo confirm, type the username exactly below."
        );
        TextField input = new TextField();

        Label error = smallErrorLabel();

        VBox form = new VBox(8, info, input, error);
        pane.setContent(form);

        ButtonType RESET = new ButtonType("Reset password", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, RESET);

        Button okBtn = (Button) pane.lookupButton(RESET);
        okBtn.setDisable(true);

        Runnable validate = () -> {
            String typed = safe(input.getText());
            if (typed.isEmpty()) {
                error.setText("Please type the username.");
                okBtn.setDisable(true);
            } else if (!typed.equals(expectedUsername)) {
                error.setText("Username does not match (case-sensitive).");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };

        input.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt -> bt == RESET ? input.getText().trim() : null);

        Optional<String> res = dlg.showAndWait();
        return res.isPresent() && res.get().equals(expectedUsername);
    }
    
    /**
     * Shows a "Course code" to delete dialog.
     * Returns true only when the exact course code (case-insensitive) is typed and user confirms.
     */
    public static boolean confirmDeleteByName(Course c) {
        Dialog<String> dlg = new Dialog<>();
        dlg.setTitle("Confirm Delete");
        dlg.setHeaderText("Type the COURSE CODE to delete this course");
        var pane = dlg.getDialogPane();

        Label info = new Label(
                "You are about to delete: " + c.courseCode() +
                "\nTo confirm, type the course code below."
        );
        TextField input = new TextField();
        input.setPromptText("Course code");

        Label error = smallErrorLabel();

        VBox form = new VBox(8, info, input, error);
        pane.setContent(form);

        ButtonType DELETE = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, DELETE);

        Button okBtn = (Button) pane.lookupButton(DELETE);
        okBtn.setDisable(true);

        String expected = safe(c.courseCode());
        Runnable validate = () -> {
            String typed = safe(input.getText());
            if (typed.isEmpty()) {
                error.setText("Please type the course code.");
                okBtn.setDisable(true);
            } else if (!typed.equalsIgnoreCase(expected)) {
                error.setText("Course code does not match.");
                okBtn.setDisable(true);
            } else {
                error.setText("");
                okBtn.setDisable(false);
            }
        };
        input.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt -> bt == DELETE ? input.getText().trim() : null);

        Optional<String> res = dlg.showAndWait();
        return res.isPresent() && res.get().equalsIgnoreCase(expected);
    }

    /**
     * Shows an Add Room dialog (Name/Capacity) with inline validation.
     * Returns the created Room (id=0 placeholder) or empty if cancelled.
     */
    public static Optional<Room> addRoomDialog() {
        Dialog<Room> dlg = new Dialog<>();
        dlg.setTitle("Add Room");
        dlg.setHeaderText("Enter room values and press Create");
        var pane = dlg.getDialogPane();

        Label l0 = new Label("Room code (e.g., C3-72):");
        Label l1 = new Label("Room name:");
        Label l2 = new Label("Capacity:");

        TextField t0 = new TextField();
        TextField t1 = new TextField();
        TextField t2 = new TextField();

        Label error = smallErrorLabel();

        VBox form = new VBox(8, l0, t0, l1, t1, l2, t2, error);
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        okBtn.setText("Create");
        okBtn.setDisable(true);

        Runnable validate = () -> {
            String code = safe(t0.getText());
            String name = safe(t1.getText());
            String capStr = safe(t2.getText());
            if (code.trim().isEmpty()) {
                error.setText("Room code must not be empty.");
                okBtn.setDisable(true);
                return;
            }
            if (name.trim().isEmpty()) {
                error.setText("Room name must not be empty.");
                okBtn.setDisable(true);
                return;
            }
            try {
                int cap = Integer.parseInt(capStr.trim());
                if (cap <= 0) throw new NumberFormatException();
                error.setText("");
                okBtn.setDisable(false);
            } catch (NumberFormatException ex) {
                error.setText("Capacity must be a positive integer.");
                okBtn.setDisable(true);
            }
        };

        t0.textProperty().addListener((o, a, b) -> validate.run());
        t1.textProperty().addListener((o, a, b) -> validate.run());
        t2.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt -> {
            if (bt == ButtonType.OK) {
                int cap = Integer.parseInt(t2.getText().trim());
                return new Room(0, t0.getText().trim(), t1.getText().trim(), cap);
            }
            return null;
        });

        return dlg.showAndWait();
    }

    /**
     * Shows an Edit Room dialog prefilled with the given room.
     * Returns the updated Room (same id) or empty if cancelled.
     */
    public static Optional<Room> editRoomDialog(Room r) {
        Dialog<Room> dlg = new Dialog<>();
        dlg.setTitle("Edit Room");
        dlg.setHeaderText("Update room fields and press Save");
        var pane = dlg.getDialogPane();

        Label l0 = new Label("Room code (e.g., C3-72):");
        Label l1 = new Label("Room name:");
        Label l2 = new Label("Capacity:");

        TextField t0 = new TextField(safe(r.code()));
        TextField t1 = new TextField(safe(r.name()));
        TextField t2 = new TextField(String.valueOf(r.capacity()));

        Label error = smallErrorLabel();

        VBox form = new VBox(8, l0, t0, l1, t1, l2, t2, error);
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        okBtn.setText("Save");

        Runnable validate = () -> {
            String code = safe(t0.getText());
            String name = safe(t1.getText());
            String capStr = safe(t2.getText());
            if (code.trim().isEmpty()) {
                error.setText("Room code must not be empty.");
                okBtn.setDisable(true);
                return;
            }
            if (name.trim().isEmpty()) {
                error.setText("Room name must not be empty.");
                okBtn.setDisable(true);
                return;
            }
            try {
                int cap = Integer.parseInt(capStr.trim());
                if (cap <= 0) throw new NumberFormatException();
                error.setText("");
                okBtn.setDisable(false);
            } catch (NumberFormatException ex) {
                error.setText("Capacity must be a positive integer.");
                okBtn.setDisable(true);
            }
        };

        t0.textProperty().addListener((o, a, b) -> validate.run());
        t1.textProperty().addListener((o, a, b) -> validate.run());
        t2.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();

        dlg.setResultConverter(bt -> {
            if (bt == ButtonType.OK) {
                int cap = Integer.parseInt(t2.getText().trim());
                return new Room(r.id(), t0.getText().trim(), t1.getText().trim(), cap);
            }
            return null;
        });

        return dlg.showAndWait();
    }

    private Dialogs() {}
}
