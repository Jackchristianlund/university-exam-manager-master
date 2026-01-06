package ui;

import auth.Session;
import dao.CourseDao;
import dao.StudentDao;
import dao.impl.CourseDaoJdbc;
import dao.impl.StudentDaoJdbc;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import model.*;
import service.CourseSignupService;
import service.ExamService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Controller for students to manage their course enrollments.
 * Students can sign up for courses and leave courses.
 * Displays two tables: enrolled courses and available courses.
 * Integrates with CourseSignupService and ExamService for business logic.
 * 
 * @author Kinga Dorota Dinter
 */
public class MyCoursesController {

    @FXML private TableView<CourseRow> myCoursesTable;
    @FXML private TableColumn<CourseRow, String> enrolledCourseCodeColumn;
    @FXML private TableColumn<CourseRow, String> enrolledCourseTitleColumn;
    @FXML private TableColumn<CourseRow, String> enrolledCreditsColumn;
    @FXML private TableColumn<CourseRow, String> enrollmentDateColumn;
    
    @FXML private TableView<Course> availableCoursesTable;
    @FXML private TableColumn<Course, String> availableCourseCodeColumn;
    @FXML private TableColumn<Course, String> availableCourseTitleColumn;
    @FXML private TableColumn<Course, String> availableCreditsColumn;
    @FXML private TableColumn<Course, String> availableExamDateColumn;
    
    @FXML private HBox enrolledToolbar;
    @FXML private HBox availableToolbar;
    @FXML private TextField searchField;
    
    private final StudentDao studentDao = new StudentDaoJdbc();
    private final CourseDao courseDao = new CourseDaoJdbc();
    private final CourseSignupService signupService = new CourseSignupService();
    private final ExamService examService = new ExamService();
    
    private final ObservableList<CourseRow> enrolledCourses = FXCollections.observableArrayList();
    private final ObservableList<Course> availableCourses = FXCollections.observableArrayList();
    
    private Student currentStudent;

    // Simple debounce for search to avoid spamming queries
    private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(400));
    private int searchSeq = 0;

    @FXML
    public void initialize() {
        // Setup enrolled courses table
        enrolledCourseCodeColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().course.courseCode()));
        enrolledCourseTitleColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().course.courseTitle()));
        enrolledCreditsColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(String.valueOf(cell.getValue().course.credits())));
        enrollmentDateColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().signup.enrollmentDate().toString()));
        
        myCoursesTable.setItems(enrolledCourses);
        
        // Setup available courses table
        availableCourseCodeColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().courseCode()));
        availableCourseTitleColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(cell.getValue().courseTitle()));
        availableCreditsColumn.setCellValueFactory(cell -> 
            new ReadOnlyStringWrapper(String.valueOf(cell.getValue().credits())));

        // Show the first scheduled exam date for each course, if any
        availableExamDateColumn.setCellValueFactory(cell -> {
            Course course = cell.getValue();
            List<Exam> exams = examService.findByCourseId(course.id());
            if (exams == null || exams.isEmpty()) {
                return new ReadOnlyStringWrapper("No exam");
            }
            Exam first = exams.get(0);
            return new ReadOnlyStringWrapper(first.examDate() != null ? first.examDate().toString() : "No exam");
        });
        
        availableCoursesTable.setItems(availableCourses);
        
        // Setup toolbar buttons
        Button btnLeaveCourse = new Button("Leave Course");
        btnLeaveCourse.setOnAction(e -> onLeaveCourse());
        
        Button btnRefreshEnrolled = new Button("Refresh");
        btnRefreshEnrolled.setOnAction(e -> loadEnrolledCourses());
        
        if (enrolledToolbar != null) {
            enrolledToolbar.getChildren().addAll(btnLeaveCourse, btnRefreshEnrolled);
        }
        
        Button btnEnroll = new Button("Enroll in Course");
        btnEnroll.setOnAction(e -> onEnrollInCourse());
        
        Button btnSearch = new Button("Search");
        btnSearch.setOnAction(e -> searchCourses());
        
        Button btnRefreshAvailable = new Button("Refresh");
        btnRefreshAvailable.setOnAction(e -> loadAvailableCourses());
        
        if (availableToolbar != null) {
            availableToolbar.getChildren().addAll(btnEnroll, btnSearch, btnRefreshAvailable);
        }
        
        // Setup search with basic debounce
        if (searchField != null) {
            searchField.textProperty().addListener((obs, oldV, newV) -> onSearchChanged(newV));
        }
        
        // Load data
        loadCurrentStudent();
        loadEnrolledCourses();
        loadAvailableCourses();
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
    
    private void loadEnrolledCourses() {
        enrolledCourses.clear();
        
        if (currentStudent == null) {
            return;
        }
        
        List<CourseSignup> signups = signupService.getStudentCourses(currentStudent.id());
        
        for (CourseSignup signup : signups) {
            Course course = courseDao.findById(signup.courseId());
            if (course != null) {
                enrolledCourses.add(new CourseRow(course, signup));
            }
        }
    }
    
    private void loadAvailableCourses() {
        availableCourses.clear();
        
        if (currentStudent == null) {
            return;
        }
        
        List<Course> allCourses = courseDao.findAll();
        List<CourseSignup> mySignups = signupService.getStudentCourses(currentStudent.id());
        
        // Filter out courses the student is already enrolled in
        List<Integer> enrolledCourseIds = mySignups.stream()
            .map(CourseSignup::courseId)
            .collect(Collectors.toList());
        
        List<Course> available = allCourses.stream()
            .filter(course -> !enrolledCourseIds.contains(course.id()))
            .filter(this::isWithinRegistrationDeadline)
            .collect(Collectors.toList());
        
        availableCourses.setAll(available);
    }
    
    private void searchCourses() {
        if (currentStudent == null || searchField == null) {
            return;
        }

        String query = searchField.getText().trim().toLowerCase();

        if (query.isEmpty()) {
            loadAvailableCourses();
            return;
        }

        List<Course> allCourses = courseDao.findAll();
        List<CourseSignup> mySignups = signupService.getStudentCourses(currentStudent.id());
        
        List<Integer> enrolledCourseIds = mySignups.stream()
            .map(CourseSignup::courseId)
            .collect(Collectors.toList());
        
        List<Course> filtered = allCourses.stream()
            .filter(course -> !enrolledCourseIds.contains(course.id()))
            .filter(this::isWithinRegistrationDeadline)
            .filter(course -> 
                course.courseCode().toLowerCase().contains(query) ||
                course.courseTitle().toLowerCase().contains(query))
            .collect(Collectors.toList());
        
        availableCourses.setAll(filtered);
    }

    /**
     * Checks whether the course is still within its registration deadline.
     *
     * The same rule is used when actually enrolling:
     * - AUTUMN courses: registration closes 1st September of semesterYear
     * - SPRING (and everything else): registration closes 1st February of semesterYear
     *
     * @param course - course to evaluate
     * @return true if today is on or before the deadline, false otherwise
     */
    private boolean isWithinRegistrationDeadline(Course course) {
        LocalDate today = LocalDate.now();
        String sem = course.semester();
        int year = course.semesterYear();

        LocalDate deadline;
        if ("AUTUMN".equalsIgnoreCase(sem)) {
            deadline = LocalDate.of(year, 9, 1);
        } else {
            // Default to SPRING behaviour if anything else
            deadline = LocalDate.of(year, 2, 1);
        }

        return !today.isAfter(deadline);
    }

    /**
     * Handles text changes in the search field with a small debounce.
     */
    private void onSearchChanged(String newText) {
        if (searchField == null) {
            return;
        }

        searchDebounce.stop();
        int ticket = ++searchSeq;

        searchDebounce.setOnFinished(e -> {
            if (ticket != searchSeq) {
                return;
            }
            searchCourses();
        });

        searchDebounce.playFromStart();
    }
    
    private void onEnrollInCourse() {
        Course selected = availableCoursesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Selection", "Please select a course to enroll in.");
            return;
        }
        
        if (currentStudent == null) {
            showError("Error", "Student profile not found.");
            return;
        }

        // Enforce semester registration deadlines for course signup based on
        // the course semester and year:
        // - AUTUMN courses: registration closes 1st September of semesterYear
        // - SPRING courses: registration closes 1st February of semesterYear
        LocalDate today = LocalDate.now();
        String sem = selected.semester();
        int year = selected.semesterYear();
        LocalDate deadline;
        if ("AUTUMN".equalsIgnoreCase(sem)) {
            deadline = LocalDate.of(year, 9, 1);
        } else {
            // Default to SPRING behaviour if anything else
            deadline = LocalDate.of(year, 2, 1);
        }
        if (today.isAfter(deadline)) {
            showError("Registration closed",
                "The registration deadline for this course has passed (" + deadline + ").");
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Enrollment");
        confirm.setHeaderText("Enroll in " + selected.fullName() + "?");
        confirm.setContentText("You will be enrolled in this course.");
        
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            CourseSignup signup = signupService.enrollStudent(currentStudent.id(), selected.id());
            
            if (signup != null) {
                showInfo("Success", "You have been enrolled in " + selected.fullName());
                loadEnrolledCourses();
                loadAvailableCourses();
            } else {
                showError("Error", "Failed to enroll in course. You may already be enrolled.");
            }
        }
    }
    
    private void onLeaveCourse() {
        CourseRow selected = myCoursesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("No Selection", "Please select a course to leave.");
            return;
        }
        
        if (currentStudent == null) {
            showError("Error", "Student profile not found.");
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Leave");
        confirm.setHeaderText("Leave " + selected.course.fullName() + "?");
        confirm.setContentText("You will be unenrolled from this course. Any grades will be lost.");
        
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            boolean success = signupService.unenrollStudent(
                currentStudent.id(), selected.course.id());
            
            if (success) {
                showInfo("Success", "You have left " + selected.course.fullName());
                loadEnrolledCourses();
                loadAvailableCourses();
            } else {
                showError("Cannot leave course", "You are still registered for an exam in this course. Please withdraw from the exam first.");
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
     * Helper class to hold course and signup info for table display
     */
    private static class CourseRow {
        final Course course;
        final CourseSignup signup;
        
        CourseRow(Course course, CourseSignup signup) {
            this.course = course;
            this.signup = signup;
        }
    }
}

