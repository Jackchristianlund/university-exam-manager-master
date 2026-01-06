package ui;

import auth.Session;
import dao.AccountDao;
import dao.CourseDao;
import dao.StudentDao;
import dao.TeacherDao;
import dao.impl.AccountDaoJdbc;
import dao.impl.CourseDaoJdbc;
import dao.impl.StudentDaoJdbc;
import dao.impl.TeacherDaoJdbc;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import model.*;
import service.RoomService;
import service.CourseSignupService;
import service.ExamService;
import service.StudentExamRegistrationService;
import util.Log;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Controller for teachers to set and manage grades for students in their courses.
 * Teachers can only grade students enrolled in courses they teach.
 *
 * @author Kinga Dorota Dinter
 */
public class EnterGradesController {

    @FXML private VBox mainContainer;
    @FXML private ComboBox<Course> courseSelector;
    @FXML private TableView<StudentGradeRow> studentTable;
    @FXML private TableColumn<StudentGradeRow, String> studentNameColumn;
    @FXML private TableColumn<StudentGradeRow, String> studentEmailColumn;
    @FXML private TableColumn<StudentGradeRow, String> currentGradeColumn;
    @FXML private HBox toolbarHost;
    @FXML private TableView<Exam> upcomingExamsTable;
    @FXML private TableColumn<Exam, String> upcomingExamDateColumn;
    @FXML private TableColumn<Exam, String> upcomingRoomCodeColumn;
    @FXML private TableColumn<Exam, String> upcomingRoomNameColumn;

    private final TeacherDao teacherDao = new TeacherDaoJdbc();
    private final CourseDao courseDao = new CourseDaoJdbc();
    private final StudentDao studentDao = new StudentDaoJdbc();
    private final AccountDao accountDao = new AccountDaoJdbc();
    private final CourseSignupService signupService = new CourseSignupService();
    private final ExamService examService = new ExamService();
    private final StudentExamRegistrationService registrationService = new StudentExamRegistrationService();
    private final RoomService roomService = new RoomService();
    
    private final ObservableList<Course> teacherCourses = FXCollections.observableArrayList();
    private final ObservableList<StudentGradeRow> studentRows = FXCollections.observableArrayList();
    
    private Teacher currentTeacher;

    @FXML
    public void initialize() {
        // Setup course selector
        courseSelector.setItems(teacherCourses);
        courseSelector.setConverter(new javafx.util.StringConverter<Course>() {
            @Override
            public String toString(Course course) {
                return course != null ? course.fullName() : "";
            }
            
            @Override
            public Course fromString(String string) {
                return null;
            }
        });
        
        courseSelector.setOnAction(e -> onCourseSelected());
        
        // Setup students table
        studentNameColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().student.fullName()));
        studentEmailColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().student.email()));
        currentGradeColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().currentGrade != null ? cell.getValue().currentGrade : "No grade"));
        
        studentTable.setItems(studentRows);

        // Setup upcoming exams table
        if (upcomingExamsTable != null) {
            upcomingExamDateColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().examDate() != null
                    ? cell.getValue().examDate().toString()
                    : ""));
            upcomingRoomCodeColumn.setCellValueFactory(cell -> {
                Integer roomId = cell.getValue().roomId();
                Room room = (roomId != null) ? roomService.findById(roomId) : null;
                String code = room != null && room.code() != null ? room.code() : "";
                return new ReadOnlyStringWrapper(code);
            });
            upcomingRoomNameColumn.setCellValueFactory(cell -> {
                Integer roomId = cell.getValue().roomId();
                Room room = (roomId != null) ? roomService.findById(roomId) : null;
                String name = room != null && room.name() != null ? room.name() : "";
                return new ReadOnlyStringWrapper(name);
            });
        }
        
        // Setup toolbar buttons
        Button btnSetGrade = new Button("Set/Update Grade");
        btnSetGrade.setOnAction(e -> onSetGrade());
        
        Button btnRemoveGrade = new Button("Remove Grade");
        btnRemoveGrade.setOnAction(e -> onRemoveGrade());
        
        Button btnRefresh = new Button("Refresh");
        btnRefresh.setOnAction(e -> refreshStudentList());
        
        if (toolbarHost != null) {
            toolbarHost.getChildren().addAll(btnSetGrade, btnRemoveGrade, btnRefresh);
        }
        
        // Load teacher's courses
        loadTeacherCourses();
    }
    
    private void loadTeacherCourses() {
        Account account = Session.getCurrentAccount();
        if (account == null || !"TEACHER".equals(account.role())) {
            showError("Access Denied", "Only teachers can access this page.");
            return;
        }
        
        currentTeacher = teacherDao.findByAccountId(account.id());
        if (currentTeacher == null) {
            showError("Error", "Teacher profile not found.");
            return;
        }
        
        List<Course> courses = courseDao.findByTeacherId(currentTeacher.id());
        teacherCourses.setAll(courses);
        
        if (!courses.isEmpty()) {
            courseSelector.getSelectionModel().selectFirst();
            onCourseSelected();
        }
    }
    
    private void onCourseSelected() {
        Course selected = courseSelector.getSelectionModel().getSelectedItem();
        if (selected == null) {
            studentRows.clear();
            if (upcomingExamsTable != null) {
                upcomingExamsTable.getItems().clear();
            }
            return;
        }
        refreshStudentList();
        refreshUpcomingExams();
    }
    
    private void refreshStudentList() {
        studentRows.clear();
        
        Course selectedCourse = courseSelector.getSelectionModel().getSelectedItem();
        if (selectedCourse == null) {
            return;
        }
        
        // Get all students enrolled in this course
        List<CourseSignup> signups = signupService.getCourseStudents(selectedCourse.id());

        // For now, we assume the first exam for the course
        // is the one being graded.
        List<Exam> exams = examService.findByCourseId(selectedCourse.id());
        Exam exam = exams.isEmpty() ? null : exams.get(0);

        for (CourseSignup signup : signups) {
            Student student = studentDao.findById(signup.studentId());
            if (student != null) {
                String currentGrade = null;
                if (exam != null) {
                    var reg = registrationService.findByStudentAndExam(student.id(), exam.id());
                    if (reg != null) {
                        currentGrade = reg.grade();
                    }
                }
                studentRows.add(new StudentGradeRow(student, signup, currentGrade));
            }
        }
    }

    /**
     * Loads upcoming exams (today or later) for the selected course
     * into the small table below the students.
     */
    private void refreshUpcomingExams() {
        if (upcomingExamsTable == null) {
            return; // View might be older/no upcoming exams section
        }

        upcomingExamsTable.getItems().clear();

        Course selectedCourse = courseSelector.getSelectionModel().getSelectedItem();
        if (selectedCourse == null) {
            return;
        }

        List<Exam> exams = examService.findByCourseId(selectedCourse.id());
        java.time.LocalDate today = java.time.LocalDate.now();

        for (Exam exam : exams) {
            if (exam.examDate() != null && !exam.examDate().isBefore(today)) {
                upcomingExamsTable.getItems().add(exam);
            }
        }
    }
    
    private void onSetGrade() {
        StudentGradeRow selected = studentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Selection", "Please select a student to grade.");
            return;
        }
        
        // Resolve course and exam up front so we can display context
        Course course = courseSelector.getSelectionModel().getSelectedItem();
        if (course == null) {
            showError("No Course", "No course selected.");
            return;
        }

        List<Exam> exams = examService.findByCourseId(course.id());
        if (exams.isEmpty()) {
            showError("No Exam", "There is no scheduled exam for this course.");
            return;
        }
        Exam exam = exams.get(0);

        // Block entering grades for exams that have not yet taken place
        if (exam.examDate() != null && exam.examDate().isAfter(java.time.LocalDate.now())) {
            showError("Too Early", "You cannot enter grades before the exam date (" + exam.examDate() + ").");
            return;
        }

        // Create grade dialog (course + fixed exam date + grade selector)
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Set Grade");
        dialog.setHeaderText("Set grade for " + selected.student.fullName());

        Label courseLabel = new Label("Course: " + course.fullName());
        Label examDateLabel = new Label("Exam date: " + exam.examDate());

        ComboBox<String> gradeCombo = new ComboBox<>(
            FXCollections.observableArrayList("A", "B", "C", "D", "E", "F"));
        gradeCombo.setValue(selected.currentGrade != null ? selected.currentGrade : "A");

        VBox content = new VBox(10);
        content.getChildren().addAll(
            courseLabel,
            examDateLabel,
            new Label("Grade:"), gradeCombo
        );

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        
        dialog.setResultConverter(button -> {
            if (button == ButtonType.OK) {
                return gradeCombo.getValue();
            }
            return null;
        });
        
        Optional<String> result = dialog.showAndWait();
        result.ifPresent(grade -> {
            boolean ok = registrationService.setGrade(selected.student.id(), exam, grade);
            if (ok) {
                String baseUsername = Session.getCurrentAccount() != null && Session.getCurrentAccount().username() != null
                        ? Session.getCurrentAccount().username()
                        : String.valueOf(currentTeacher.id());
                String auditUsername = "teacher:" + baseUsername;
                String studentUsername = resolveStudentUsername(selected.student);
                String studentLabel = "student:" + studentUsername;
                String courseCode = course.courseCode();
                String courseTitle = course.courseTitle();
                Log.audit(auditUsername, "EXAM", "SET_GRADE",
                    "Teacher " + baseUsername + " set grade for " + studentLabel + " to " + grade
                        + " in course code: " + courseCode + " - course name: " + courseTitle);
                refreshStudentList();
                showInfo("Success", "Grade set successfully.");
            } else {
                showError("Error", "Failed to set grade.");
            }
        });
    }
    
    private void onRemoveGrade() {
        StudentGradeRow selected = studentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Selection", "Please select a student.");
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm");
        confirm.setHeaderText("Remove grade for " + selected.student.fullName() + "?");
        confirm.setContentText("This will delete the exam record.");
        
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            Course course = courseSelector.getSelectionModel().getSelectedItem();
            if (course == null) {
                showError("No Course", "No course selected.");
                return;
            }

            List<Exam> exams = examService.findByCourseId(course.id());
            if (exams.isEmpty()) {
                showError("No Exam", "There is no scheduled exam for this course.");
                return;
            }

            Exam exam = exams.get(0);

            // Block removing grades for exams that have not yet taken place
            if (exam.examDate() != null && exam.examDate().isAfter(java.time.LocalDate.now())) {
                showError("Too Early", "You cannot remove grades before the exam date (" + exam.examDate() + ").");
                return;
            }

            // Capture the grade before clearing so we can log what was removed
            String previousGrade = selected.currentGrade;

            boolean ok = registrationService.clearGrade(selected.student.id(), exam);
            if (ok) {
                String baseUsername = Session.getCurrentAccount() != null && Session.getCurrentAccount().username() != null
                        ? Session.getCurrentAccount().username()
                        : String.valueOf(currentTeacher.id());
                String auditUsername = "teacher:" + baseUsername;
                String studentUsername = resolveStudentUsername(selected.student);
                String studentLabel = "student:" + studentUsername;
                String courseCode = course.courseCode();
                String courseTitle = course.courseTitle();
                Log.audit(auditUsername, "EXAM", "REMOVE_GRADE",
                    "Teacher " + baseUsername + " removed grade " + previousGrade + " for " + studentLabel
                        + " in course code: " + courseCode + " - course name: " + courseTitle);
                refreshStudentList();
                showInfo("Success", "Grade removed successfully.");
            } else {
                showError("Error", "Failed to remove grade.");
            }
        }
    }
    
    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
    
    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Resolves a student label for logging in the form student:username.
     * Falls back to the student id if no linked account is found.
     */
    private String resolveStudentUsername(Student student) {
        if (student == null) {
            return "unknown";
        }
        if (student.accountId() > 0) {
            try {
                var account = accountDao.findById(student.accountId());
                if (account != null && account.username() != null && !account.username().isBlank()) {
                    return account.username();
                }
            } catch (SQLException e) {
                // Fall through to id-based label if lookup fails
                Log.error("Failed to resolve account username for student id=" + student.id() + ": " + e.getMessage());
            }
        }
        return String.valueOf(student.id());
    }
    
    /**
     * Helper class to hold student, signup, and grade info for table display
     */
    private static class StudentGradeRow {
        final Student student;
        final CourseSignup signup; // kept for possible future filtering or auditing needs
        final String currentGrade;
        
        StudentGradeRow(Student student, CourseSignup signup, String currentGrade) {
            this.student = student;
            this.signup = signup;
            this.currentGrade = currentGrade;
        }
    }
}

