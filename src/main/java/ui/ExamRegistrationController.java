package ui;

import auth.Session;
import dao.CourseDao;
import dao.StudentDao;
import dao.RoomDao;
import dao.impl.CourseDaoJdbc;
import dao.impl.StudentDaoJdbc;
import dao.impl.RoomDaoJdbc;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import model.*;
import service.CourseSignupService;
import service.ExamService;
import service.StudentExamRegistrationService;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Controller for students to register for exams in their enrolled courses.
 * Students can only register for exams in courses they are enrolled in.
 *
 * @author Kinga Dorota Dinter
 */
public class ExamRegistrationController {

    @FXML private TableView<ExamRegistrationRow> examsTable;
    @FXML private TableColumn<ExamRegistrationRow, String> courseColumn;
    @FXML private TableColumn<ExamRegistrationRow, String> examDateColumn;
    @FXML private TableColumn<ExamRegistrationRow, String> roomColumn;
    @FXML private TableColumn<ExamRegistrationRow, String> statusColumn;
    @FXML private TableColumn<ExamRegistrationRow, String> gradeColumn;
    @FXML private HBox toolbarHost;
    
    private final StudentDao studentDao = new StudentDaoJdbc();
    private final CourseDao courseDao = new CourseDaoJdbc();
    private final RoomDao roomDao = new RoomDaoJdbc();
    private final CourseSignupService signupService = new CourseSignupService();
    private final ExamService examService = new ExamService();
    private final StudentExamRegistrationService registrationService = new StudentExamRegistrationService();
    
    private final ObservableList<ExamRegistrationRow> examRows = FXCollections.observableArrayList();
    
    private Student currentStudent;

    @FXML
    public void initialize() {
        // Setup table columns
        courseColumn.setCellValueFactory(cell ->
            new ReadOnlyStringWrapper(cell.getValue().course.fullName()));
        examDateColumn.setCellValueFactory(cell -> {
            Exam exam = cell.getValue().exam;
            if (exam != null) {
                return new ReadOnlyStringWrapper(exam.examDate().toString());
            }
            return new ReadOnlyStringWrapper("No exam scheduled");
        });

        roomColumn.setCellValueFactory(cell -> {
            Exam exam = cell.getValue().exam;
            if (exam == null || exam.roomId() <= 0) {
                return new ReadOnlyStringWrapper("-");
            }
            Room room = roomDao.findById(exam.roomId());
            if (room == null) {
                return new ReadOnlyStringWrapper("-");
            }
            String code = room.code() == null ? "" : room.code();
            String name = room.name() == null ? "" : room.name();
            String label = code.isEmpty() ? name : (name.isEmpty() ? code : code + " " + name);
            return new ReadOnlyStringWrapper(label.isEmpty() ? "-" : label);
        });

        gradeColumn.setCellValueFactory(cell -> {
            ExamRegistrationRow row = cell.getValue();
            if (row.exam == null || currentStudent == null) {
                return new ReadOnlyStringWrapper("-");
            }
            var reg = registrationService.findByStudentAndExam(currentStudent.id(), row.exam.id());
            String grade = (reg != null && reg.grade() != null) ? reg.grade() : "-";
            return new ReadOnlyStringWrapper(grade);
        });

        statusColumn.setCellValueFactory(cell -> {
            ExamRegistrationRow row = cell.getValue();
            if (row.exam == null || currentStudent == null) {
                return new ReadOnlyStringWrapper("No exam");
            }
            var reg = registrationService.findByStudentAndExam(currentStudent.id(), row.exam.id());
            return new ReadOnlyStringWrapper(reg != null ? "Registered" : "Not registered");
        });
        
        examsTable.setItems(examRows);
        
        // Setup toolbar buttons
        Button btnRegister = new Button("Register for Exam");
        btnRegister.setOnAction(e -> onRegisterForExam());
        
        Button btnWithdraw = new Button("Withdraw from Exam");
        btnWithdraw.setOnAction(e -> onWithdrawFromExam());
        
        Button btnRefresh = new Button("Refresh");
        btnRefresh.setOnAction(e -> loadExamData());
        
        if (toolbarHost != null) {
            toolbarHost.getChildren().addAll(btnRegister, btnWithdraw, btnRefresh);
        }
        
        // Load data
        loadCurrentStudent();
        loadExamData();
    }
    
    private void loadCurrentStudent() {
        Account account = Session.getCurrentAccount();
        if (account == null || !"STUDENT".equals(account.role())) {
            showError("Access Denied", "Only students can access this page.");
            return;
        }
        
        currentStudent = studentDao.findByAccountId(account.id());
        if (currentStudent == null) {
            showError("Error", "Student profile not found.");
        }
    }
    
    private void loadExamData() {
        examRows.clear();
        
        if (currentStudent == null) {
            return;
        }
        
        // Get all courses the student is enrolled in
        List<CourseSignup> signups = signupService.getStudentCourses(currentStudent.id());
        
        for (CourseSignup signup : signups) {
            Course course = courseDao.findById(signup.courseId());
            if (course != null) {
                // Exams are course based. Pick the nearest exam (if any).
                List<Exam> exams = examService.findByCourseId(course.id());
                Exam exam = exams.isEmpty() ? null : exams.get(0);

                examRows.add(new ExamRegistrationRow(course, signup, exam));
            }
        }
    }
    
    private void onRegisterForExam() {
        ExamRegistrationRow selected = examsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Selection", "Please select a course to register for exam.");
            return;
        }
        
        if (selected.exam == null) {
            showError("No Exam", "There is no scheduled exam for this course.");
            return;
        }

        // Enforce semester registration deadlines based on the course
        // semester and year rather than guessing from the exam date:
        // - AUTUMN courses: registration closes 1st September of semesterYear
        // - SPRING courses: registration closes 1st February of semesterYear
        LocalDate today = LocalDate.now();
        String sem = selected.course.semester();
        int year = selected.course.semesterYear();
        LocalDate registrationDeadline;
        if ("AUTUMN".equalsIgnoreCase(sem)) {
            registrationDeadline = LocalDate.of(year, 9, 1);
        } else {
            registrationDeadline = LocalDate.of(year, 2, 1);
        }
        if (today.isAfter(registrationDeadline)) {
            showError("Registration closed",
                "The registration deadline for this exam has passed (" + registrationDeadline + ").");
            return;
        }

        // Register current student for the selected exam
        var reg = registrationService.register(currentStudent.id(), selected.exam);
        if (reg != null) {
            // Logging is handled inside StudentExamRegistrationService.register
            showInfo("Success", "You have been registered for the exam.");
            loadExamData();
        } else {
            showError("Error", "Failed to register for exam.");
        }
    }
    
    private void onWithdrawFromExam() {
        ExamRegistrationRow selected = examsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Selection", "Please select an exam to withdraw from.");
            return;
        }
        
        if (selected.exam == null) {
            showError("No Exam", "There is no scheduled exam for this course.");
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Withdrawal");
        confirm.setHeaderText("Withdraw from exam in " + selected.course.fullName() + "?");
        confirm.setContentText("This will remove your exam registration.");
        
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            // Check current registration and grade to decide whether
            // withdraw is allowed and what message to show.
            var currentReg = registrationService.findByStudentAndExam(currentStudent.id(), selected.exam.id());
            if (currentReg == null) {
                showError("Not registered", "You are not registered for this exam.");
                return;
            }
            if (currentReg.grade() != null) {
                showError("Cannot withdraw", "You cannot withdraw from this exam because a grade has already been set.");
                return;
            }

            // Enforce withdrawal deadline: 14 days before the exam date
            LocalDate today = LocalDate.now();
            LocalDate examDate = selected.exam.examDate();
            if (examDate != null && !today.isBefore(examDate.minusDays(14))) {
                showError("Cannot withdraw",
                    "You can only withdraw until 14 days before the exam (deadline: "
                        + examDate.minusDays(14) + ").");
                return;
            }

            boolean success = registrationService.withdraw(currentStudent.id(), selected.exam);

            if (success) {
                // Logging is handled inside StudentExamRegistrationService.withdraw
                showInfo("Success", "You have withdrawn from the exam.");
                loadExamData();
            } else {
                showError("Error", "Failed to withdraw from exam.");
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
     * Helper class to hold exam registration data for table display
     */
    private static class ExamRegistrationRow {
        final Course course;
        final Exam exam;

        ExamRegistrationRow(Course course, CourseSignup signup, Exam exam) {
            this.course = course;
            this.exam = exam;
        }
    }
}

