package ui;

import auth.Session;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import dao.AccountDao;
import dao.impl.AccountDaoJdbc;
import model.Course;
import model.CourseSignup;
import model.Exam;
import model.Student;
import service.AdminService;
import service.CourseService;
import service.CourseSignupService;
import service.ExamService;
import service.StudentExamRegistrationService;
import ui.components.TableToolbar;
import ui.components.TableToolbarHandle;
import util.Dialogs;
import util.Log;
import util.SortMapper;
import util.TablePager;

import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.HashMap;
import java.time.LocalDate;

/**
 * StudentsController — Admin screen for managing students.
 *
 * Responsibilities
 * • Table with server-paging (1-based) and JavaFX 3-state header sorting
 * • Shared toolbar: Search (debounced), Reset, Refresh, Add student
 * • CRUD via util.Dialogs; data via AdminService (no DB logic here)
 * • Sort mapping via SortMapper; paging via TablePager
 *
 * Notes
 * • Search >= 2 chars triggers fetch; blank resets; debounce prevents DB spam
 * • Reset keeps current page, clears search both visually and logically
 * • UI only — no model or DB logic here
 *
 * @author Sondre Hall Jenssen
 */
public class StudentsController {

    // ---------- FXML ----------
    @FXML private HBox toolbarHost;

    @FXML private Button btnPrev;
    @FXML private Button btnNext;
    @FXML private Label  pageInfoLabel;

    @FXML private TableView<Student>            studentsTable;
    @FXML private TableColumn<Student, String>  colUsername;
    @FXML private TableColumn<Student, String>  colFirst;
    @FXML private TableColumn<Student, String>  colLast;
    @FXML private TableColumn<Student, String>  colEmail;

    // Academic data tables for the selected student
    @FXML private TableView<CourseSignup>       coursesTable;
    @FXML private TableColumn<CourseSignup, String> colCourseCode;
    @FXML private TableColumn<CourseSignup, String> colCourseTitle;
    @FXML private TableColumn<CourseSignup, String> colCourseCredits;
    @FXML private TableColumn<CourseSignup, String> colEnrollmentDate;

    @FXML private TableView<Exam>               examsTable;
    @FXML private TableColumn<Exam, String>     colExamCourse;
    @FXML private TableColumn<Exam, String>     colExamDate;
    @FXML private TableColumn<Exam, String>     colExamGrade;
    @FXML private TableColumn<Exam, String>     colExamStatus;

    @FXML private Button btnEnrollCourse;
    @FXML private Button btnRemoveCourse;
    @FXML private Button btnRegisterExam;
    @FXML private Button btnWithdrawExam;
    @FXML private Button btnSetGrade;
    @FXML private Button btnRemoveGrade;

    // ---------- Services & backing data ----------
    private final AdminService adminService = new AdminService();
    private final AccountDao accountDao = new AccountDaoJdbc();
    private final ObservableList<Student> backing = FXCollections.observableArrayList();

    private final CourseSignupService courseSignupService = new CourseSignupService();
    private final CourseService courseService = new CourseService();
    private final ExamService examService = new ExamService();
    private final StudentExamRegistrationService examRegService = new StudentExamRegistrationService();

    private final ObservableList<CourseSignup> courseSignups = FXCollections.observableArrayList();
    private final ObservableList<Exam> exams = FXCollections.observableArrayList();

    // Cache of account id to username for the current page to avoid
    // repeated database lookups when rendering the username column.
    private Map<Integer, String> usernameCache = Collections.emptyMap();

    // ---------- View state ----------
    private int pageSize     = 25;
    private int currentPage  = 1;
    private int totalStudents = 0;

    private String  currentQuery = "";
    private String  orderBy      = "first_name";
    private boolean ascending    = true;

    // Search debounce
    private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(450));
    private int searchSeq = 0;

    // Pager + Toolbar handles
    private TablePager pager;
    private TableToolbarHandle toolbarHandle;

    private Student selectedStudent;

    // ---------- Init ----------
    @FXML
    private void initialize() {
        initColumns();

        studentsTable.setItems(backing);
        studentsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        studentsTable.setPlaceholder(new Label("No students to display"));
        colUsername.setReorderable(false);
        colFirst.setReorderable(false);
        colLast.setReorderable(false);
        colEmail.setReorderable(false);

        // When admin selects a student, load their academic data
        studentsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            selectedStudent = newSel;
            loadStudentCourses();
            loadStudentExams();
        });

        // Sort hooks
        studentsTable.getSortOrder().addListener(
            (javafx.collections.ListChangeListener<TableColumn<Student, ?>>) change -> applySortFromHeaderAndReload()
        );
        colUsername.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
        colFirst.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
        colLast.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
        colEmail.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());

        // Toolbar
        toolbarHandle = TableToolbar.create(
                this::onSearchChanged,
                this::onResetRequested,
                this::reloadPage,
                "Add Student",
                this::onAddRequested
        );
        toolbarHost.getChildren().setAll(toolbarHandle.node());

        // Pager
        pager = new TablePager(
                btnPrev,
                btnNext,
                pageInfoLabel,
                () -> currentPage,
                p -> { currentPage = p; reloadPage(); },
                () -> totalStudents,
                () -> pageSize
        );

        // Explicitly wire Prev/Next buttons to the pager so clicks always change page
        btnPrev.setOnAction(e -> {
            if (pager.goPrev()) {
                // currentPage and reloadPage are already handled via setPage in goPrev()
            }
        });
        btnNext.setOnAction(e -> {
            if (pager.goNext()) {
                // currentPage and reloadPage are already handled via setPage in goNext()
            }
        });

        // Academic data button actions
        if (btnEnrollCourse != null) {
            btnEnrollCourse.setOnAction(e -> onEnrollCourseForStudent());
        }
        if (btnRemoveCourse != null) {
            btnRemoveCourse.setOnAction(e -> onRemoveCourseForStudent());
        }
        if (btnRegisterExam != null) {
            btnRegisterExam.setOnAction(e -> onRegisterExamForStudent());
        }
        if (btnWithdrawExam != null) {
            btnWithdrawExam.setOnAction(e -> onWithdrawExamForStudent());
        }
        if (btnSetGrade != null) {
            btnSetGrade.setOnAction(e -> onSetGradeForStudent());
        }
        if (btnRemoveGrade != null) {
            btnRemoveGrade.setOnAction(e -> onRemoveGradeForStudent());
        }

        // Context menu
        studentsTable.setRowFactory(tv -> {
            TableRow<Student> row = new TableRow<>();
            var edit = new MenuItem("Edit…");
            var resetPw = new MenuItem("Reset password…");
            var del  = new MenuItem("Delete…");
            var menu = new ContextMenu(edit, resetPw, del);

            edit.setOnAction(e -> { Student s = row.getItem(); if (s != null) handleEditStudent(s); });
            resetPw.setOnAction(e -> { Student s = row.getItem(); if (s != null) handleResetPassword(s); });
            del.setOnAction(e -> { Student s = row.getItem(); if (s != null) handleDeleteStudent(s); });

            row.contextMenuProperty().bind(
                javafx.beans.binding.Bindings.when(row.emptyProperty()).then((ContextMenu) null).otherwise(menu)
            );
            return row;
        });

        // Initial load
        reloadPage();
    }

    // ---------- Columns ----------
    private void initColumns() {
        colUsername.setCellValueFactory(d -> new ReadOnlyStringWrapper(resolveUsername(d.getValue())));
        colFirst.setCellValueFactory(d -> new ReadOnlyStringWrapper(safe(d.getValue().firstName())));
        colLast.setCellValueFactory(d -> new ReadOnlyStringWrapper(safe(d.getValue().lastName())));
        colEmail.setCellValueFactory(d -> new ReadOnlyStringWrapper(safe(d.getValue().email())));

        if (coursesTable != null) {
            coursesTable.setItems(courseSignups);
            colCourseCode.setCellValueFactory(c -> new ReadOnlyStringWrapper(resolveCourse(c.getValue()).courseCode()));
            colCourseTitle.setCellValueFactory(c -> new ReadOnlyStringWrapper(resolveCourse(c.getValue()).courseTitle()));
            colCourseCredits.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(resolveCourse(c.getValue()).credits())));
            colEnrollmentDate.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().enrollmentDate().toString()));
        }

        if (examsTable != null) {
            examsTable.setItems(exams);
            colExamCourse.setCellValueFactory(e -> new ReadOnlyStringWrapper(resolveCourseForExam(e.getValue())));
            colExamDate.setCellValueFactory(e -> new ReadOnlyStringWrapper(e.getValue().examDate().toString()));
            colExamGrade.setCellValueFactory(e -> new ReadOnlyStringWrapper(resolveExamGrade(e.getValue())));
            colExamStatus.setCellValueFactory(e -> new ReadOnlyStringWrapper(resolveExamStatus(e.getValue())));
        }
    }
    
    private String resolveUsername(Student s) {
        if (s == null || s.accountId() <= 0) {
            return "-";
        }
        String cached = usernameCache.get(s.accountId());
        return cached != null ? cached : "-";
    }

    // ---------- Toolbar ----------
    private void onSearchChanged(String newText) {
        searchDebounce.stop();
        int ticket = ++searchSeq;

        searchDebounce.setOnFinished(e -> {
            if (ticket != searchSeq) return;

            String q = newText == null ? "" : newText.trim();
            if (q.isEmpty()) {
                currentQuery = "";
                reloadPage();
            } else if (q.length() >= 2) {
                currentQuery = q;
                currentPage = 1;
                reloadPage();
            }
        });

        searchDebounce.playFromStart();
    }

    private void onResetRequested() {
        // Clear the visual search field
        toolbarHandle.clearSearch();
        
        // JavaFX: clear header sort (this will trigger applySortFromHeaderAndReload)
        studentsTable.getSortOrder().clear();
        
        // Clear server query
        currentQuery = "";
        
        // Re-apply server defaults (robust if header ends up NONE)
        orderBy   = "first_name";
        ascending = true;
        reloadPage(); // keep current page
    }

    private void onAddRequested() {
        var result = Dialogs.addStudentDialog();
        if (result.isEmpty()) return;

        var s = result.get();
        try {
            var created = adminService.createStudentWithAccount(s.firstName(), s.lastName(), s.email());
            if (created != null) {
                reloadPage();
                Dialogs.showCreatedCredentials(created.username(), created.initialPassword());
            } else {
                Dialogs.info("Create failed", "The student could not be created.");
            }
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not create student.");
            ex.printStackTrace();
        }
    }

    // ---------- Sorting ----------
    private void applySortFromHeaderAndReload() {
        var mapped = SortMapper.map(
            studentsTable,
            "first_name",
            true,
            Map.of(
                "Username",  "username",
                "First Name", "first_name",
                "Last Name",  "last_name",
                "Email",      "email"
            )
        );
        orderBy   = mapped.getKey();
        ascending = mapped.getValue();
        reloadPage();
    }

    // ---------- Data ----------
    private void reloadPage() {
        try {
            totalStudents = adminService.countStudents(currentQuery);

            int totalPages = Math.max(1, (int) Math.ceil((double) totalStudents / pageSize));
            if (currentPage > totalPages) currentPage = totalPages;
            if (currentPage < 1) currentPage = 1;

            var rows = adminService.getStudentsPage(currentPage, pageSize, currentQuery, orderBy, ascending);

            // Build a per-page username cache so the username column can be
            // rendered without triggering a database lookup for each row.
            Map<Integer, String> map = new HashMap<>();
            for (Student s : rows) {
                int accountId = s.accountId();
                if (accountId <= 0) {
                    continue;
                }
                if (map.containsKey(accountId)) {
                    continue;
                }
                try {
                    var acc = accountDao.findById(accountId);
                    map.put(accountId, acc != null ? acc.username() : "-");
                } catch (Exception ex) {
                    map.put(accountId, "-");
                }
            }
            usernameCache = map;

            backing.setAll(rows);

            pager.update(totalStudents);
        } catch (Exception ex) {
            Log.error("Failed to load students page: " + ex.getMessage());
            Dialogs.error("Error", "Could not load students page.");
            ex.printStackTrace();
        }
    }

    // ---------- Academic data loading ----------
    private void loadStudentCourses() {
        courseSignups.clear();
        if (selectedStudent == null || coursesTable == null) {
            return;
        }
        List<CourseSignup> list = courseSignupService.getStudentCourses(selectedStudent.id());
        courseSignups.setAll(list);
    }

    private void loadStudentExams() {
        exams.clear();
        if (selectedStudent == null || examsTable == null) {
            return;
        }
        // Collect all exams for the student's enrolled courses
        List<CourseSignup> list = courseSignupService.getStudentCourses(selectedStudent.id());
        for (CourseSignup signup : list) {
            List<Exam> courseExams = examService.findByCourseId(signup.courseId());
            exams.addAll(courseExams);
        }
    }

    // ---------- CRUD ----------
    private void handleEditStudent(Student s) {
        var result = Dialogs.editStudentDialog(s);
        if (result.isEmpty()) return;

        var updated = result.get();
        try {
            boolean ok = adminService.updateStudent(updated);
            if (ok) {
                var acc = Session.getCurrentAccount();
                String base = (acc != null && acc.username() != null && !acc.username().isBlank()) ? acc.username() : "admin";
                String adminUser = "admin:" + base;
                Log.audit(adminUser, "STUDENT_UI", "EDIT", "Admin " + adminUser + " edited student: " + updated.firstName() + " " + updated.lastName() + " (ID: " + updated.id() + ")");
                // Reload the current page so we pick up normalized names
                reloadPage();
            } else {
                Dialogs.info("Update failed", "The student could not be updated.");
            }
        } catch (Exception ex) {
            Log.error("Failed to update student " + updated.firstName() + " " + updated.lastName() + " (ID: " + updated.id() + "): " + ex.getMessage());
            Dialogs.error("Error", "Could not update student.");
            ex.printStackTrace();
        }
    }

    private void handleDeleteStudent(Student s) {
        if (!Dialogs.confirmDeleteByLastName(s)) return;

        try {
            boolean ok = adminService.deleteStudent(s.id());
            if (ok) {
                var acc = Session.getCurrentAccount();
                String base = (acc != null && acc.username() != null && !acc.username().isBlank()) ? acc.username() : "admin";
                String adminUser = "admin:" + base;
                Log.audit(adminUser, "STUDENT_UI", "DELETE_CONFIRMED", "Admin " + adminUser + " confirmed deletion of: " + s.firstName() + " " + s.lastName());
                reloadPage();
            } else {
                Dialogs.info("Delete failed", "The student could not be deleted.");
            }
        } catch (Exception ex) {
            Log.error("Failed to delete student " + s.firstName() + " " + s.lastName() + " (ID: " + s.id() + "): " + ex.getMessage());
            Dialogs.error("Error", "Could not delete student.");
            ex.printStackTrace();
        }
    }

    private void handleResetPassword(Student s) {
        int accountId = s.accountId();
        if (accountId <= 0) {
            Dialogs.info("No account", "This student does not have a linked login account.");
            return;
        }

        // Look up the username by account id.
        String username;
        try {
            var acc = accountDao.findById(accountId);
            if (acc == null) {
                Dialogs.info("No account", "Could not find an account for this student.");
                return;
            }
            username = acc.username();
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not look up account for this student.");
            ex.printStackTrace();
            return;
        }
        boolean confirmed = Dialogs.confirmUsernameForReset(username);
        if (!confirmed) {
            return;
        }

        try {
            String newPassword = adminService.resetStudentPassword(username);
            if (newPassword != null) {
                Dialogs.showCreatedCredentials(username, newPassword);
            } else {
                Dialogs.info("Reset failed", "Could not reset password for this user.");
            }
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not reset password.");
            ex.printStackTrace();
        }
    }

    // ---------- Academic data actions ----------
    private void onEnrollCourseForStudent() {
        if (selectedStudent == null) {
            Dialogs.info("No student selected", "Please select a student first.");
            return;
        }

        // Load all courses so the admin can pick by code/title instead of id.
        java.util.List<Course> allCourses;
        try {
            allCourses = courseService.getCoursesPage(1, Integer.MAX_VALUE, "", "code", true);
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not load courses.");
            ex.printStackTrace();
            return;
        }
        if (allCourses.isEmpty()) {
            Dialogs.info("No courses", "There are no courses to enroll in yet.");
            return;
        }

        // Filter out courses the student is already enrolled in
        java.util.List<CourseSignup> currentSignups = courseSignupService.getStudentCourses(selectedStudent.id());
        java.util.Set<Integer> enrolledCourseIds = new java.util.HashSet<>();
        for (CourseSignup cs : currentSignups) {
            enrolledCourseIds.add(cs.courseId());
        }
        java.util.List<Course> available = new java.util.ArrayList<>();
        for (Course c : allCourses) {
            if (!enrolledCourseIds.contains(c.id())) {
                available.add(c);
            }
        }
        if (available.isEmpty()) {
            Dialogs.info("No available courses", "This student is already enrolled in all courses.");
            return;
        }

        Course chosen = pickCourseForStudent(available);
        if (chosen == null) {
            return;
        }
        CourseSignup signup = courseSignupService.enrollStudent(selectedStudent.id(), chosen.id());
        if (signup != null) {
            loadStudentCourses();
            loadStudentExams();
        } else {
            Dialogs.info("Enroll failed", "Could not enroll student in that course.");
        }
    }

    private void onRemoveCourseForStudent() {
        if (selectedStudent == null) {
            Dialogs.info("No student selected", "Please select a student first.");
            return;
        }
        CourseSignup selected = coursesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.info("No course selected", "Please select a course to remove.");
            return;
        }
        boolean ok = courseSignupService.unenrollStudent(selectedStudent.id(), selected.courseId());
        if (ok) {
            loadStudentCourses();
            loadStudentExams();
        } else {
            Dialogs.info("Cannot remove course", "Student is still registered for an exam in this course. Ask them (or use Exams tab) to withdraw from the exam first.");
        }
    }

    private void onRegisterExamForStudent() {
        if (selectedStudent == null) {
            Dialogs.info("No student selected", "Please select a student first.");
            return;
        }
        Exam selectedExam = examsTable.getSelectionModel().getSelectedItem();
        if (selectedExam == null) {
            Dialogs.info("No exam selected", "Please select an exam to register for.");
            return;
        }
        var reg = examRegService.register(selectedStudent.id(), selectedExam);
        if (reg != null) {
            loadStudentExams();
        } else {
            Dialogs.info("Register failed", "Could not register student for that exam.");
        }
    }

    private void onWithdrawExamForStudent() {
        if (selectedStudent == null) {
            Dialogs.info("No student selected", "Please select a student first.");
            return;
        }
        Exam selectedExam = examsTable.getSelectionModel().getSelectedItem();
        if (selectedExam == null) {
            Dialogs.info("No exam selected", "Please select an exam to withdraw from.");
            return;
        }
        var currentReg = examRegService.findByStudentAndExam(selectedStudent.id(), selectedExam.id());
        if (currentReg == null) {
            Dialogs.info("Not registered", "This student is not registered for the selected exam.");
            return;
        }
        if (currentReg.grade() != null) {
            Dialogs.info("Cannot withdraw", "Cannot withdraw because a grade has already been set for this exam.");
            return;
        }
        boolean ok = examRegService.withdraw(selectedStudent.id(), selectedExam);
        if (ok) {
            loadStudentExams();
            loadStudentCourses();
        } else {
            Dialogs.info("Withdraw failed", "Could not withdraw the student from that exam.");
        }
    }

    private void onSetGradeForStudent() {
        if (selectedStudent == null) {
            Dialogs.info("No student selected", "Please select a student first.");
            return;
        }

        Exam selectedExam = examsTable.getSelectionModel().getSelectedItem();
        if (selectedExam == null) {
            Dialogs.info("No exam selected", "Please select an exam to grade.");
            return;
        }

        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Set grade");
        dialog.setHeaderText("Set grade for " + selectedStudent.firstName() + " " + selectedStudent.lastName());

        Label courseLabel = new Label("Course: " + resolveCourseForExam(selectedExam));
        Label examDateLabel = new Label("Exam date: " + selectedExam.examDate());

        ComboBox<String> gradeCombo = new ComboBox<>(
            FXCollections.observableArrayList("A", "B", "C", "D", "E", "F"));
        gradeCombo.setValue(resolveExamGrade(selectedExam));

        VBox content = new VBox(10, courseLabel, examDateLabel, new Label("Grade:"), gradeCombo);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(button -> button == ButtonType.OK ? gradeCombo.getValue() : null);

        dialog.showAndWait().ifPresent(grade -> {
            boolean ok = examRegService.setGrade(selectedStudent.id(), selectedExam, grade);
            if (ok) {
                var acc = Session.getCurrentAccount();
                String baseUsername = (acc != null && acc.username() != null && !acc.username().isBlank())
                        ? acc.username() : "admin";
                String auditUsername = util.Log.buildActorLabel(baseUsername);
                String studentUsername = resolveUsername(selectedStudent);
                String studentLabel = "student:" + studentUsername;
                String courseLabelText = resolveCourseForExam(selectedExam);
                util.Log.audit(auditUsername, "EXAM", "SET_GRADE",
                        "Admin " + baseUsername + " set grade for " + studentLabel + " to " + grade
                                + " in " + courseLabelText);
                loadStudentExams();
                Dialogs.info("Success", "Grade set successfully.");
            } else {
                Dialogs.info("Error", "Failed to set grade.");
            }
        });
    }

    private void onRemoveGradeForStudent() {
        if (selectedStudent == null) {
            Dialogs.info("No student selected", "Please select a student first.");
            return;
        }

        Exam selectedExam = examsTable.getSelectionModel().getSelectedItem();
        if (selectedExam == null) {
            Dialogs.info("No exam selected", "Please select an exam.");
            return;
        }

        var currentReg = examRegService.findByStudentAndExam(selectedStudent.id(), selectedExam.id());
        if (currentReg == null || currentReg.grade() == null) {
            Dialogs.info("No grade", "There is no grade to remove for this exam.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm");
        confirm.setHeaderText("Remove grade for " + selectedStudent.firstName() + " " + selectedStudent.lastName() + "?");
        confirm.setContentText("This will clear the grade for this exam.");

        var result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            String previousGrade = currentReg.grade();
            boolean ok = examRegService.clearGrade(selectedStudent.id(), selectedExam);
            if (ok) {
                var acc = Session.getCurrentAccount();
                String baseUsername = (acc != null && acc.username() != null && !acc.username().isBlank())
                        ? acc.username() : "admin";
                String auditUsername = util.Log.buildActorLabel(baseUsername);
                String studentUsername = resolveUsername(selectedStudent);
                String studentLabel = "student:" + studentUsername;
                String courseLabelText = resolveCourseForExam(selectedExam);
                util.Log.audit(auditUsername, "EXAM", "REMOVE_GRADE",
                        "Admin " + baseUsername + " removed grade " + previousGrade + " for " + studentLabel
                                + " in " + courseLabelText);
                loadStudentExams();
                Dialogs.info("Success", "Grade removed successfully.");
            } else {
                Dialogs.info("Error", "Failed to remove grade.");
            }
        }
    }

    /**
     * Lets the admin pick a course from a compact drop-down.
     * Uses a ComboBox with a cell factory so each option is rendered as
     * "CODE - Title - X credits - semester - year" to make it clear which
     * course instance (term) the student will be enrolled in.
     */
    private Course pickCourseForStudent(java.util.List<Course> available) {
        Dialog<Course> dlg = new Dialog<>();
        dlg.setTitle("Enroll in course");
        dlg.setHeaderText("Select a course to enroll the student in");
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<Course> combo = new ComboBox<>(FXCollections.observableArrayList(available));
        combo.setEditable(false);
        if (!available.isEmpty()) {
            combo.getSelectionModel().selectFirst();
        }

        combo.setCellFactory(cb -> new ListCell<>() {
            @Override
            protected void updateItem(Course c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) {
                    setText(null);
                } else {
                    setText(c.courseCode() + " - " + c.courseTitle()
                            + " - " + c.credits() + " credits"
                            + " - " + c.semester() + " - " + c.semesterYear());
                }
            }
        });
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Course c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) {
                    setText(null);
                } else {
                    setText(c.courseCode() + " - " + c.courseTitle()
                            + " - " + c.credits() + " credits"
                            + " - " + c.semester() + " - " + c.semesterYear());
                }
            }
        });

        dlg.getDialogPane().setContent(combo);

        dlg.setResultConverter(button -> {
            if (button == ButtonType.OK) {
                return combo.getSelectionModel().getSelectedItem();
            }
            return null;
        });

        return dlg.showAndWait().orElse(null);
    }

    // ---------- Utils ----------
    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "-" : s;
    }

    private Course resolveCourse(CourseSignup signup) {
        Course c = courseService.findById(signup.courseId());
        if (c != null) {
            return c;
        }
        // Fallback with only id when course cannot be loaded.
        return new Course(
            signup.courseId(),
            0,
            0,
            String.valueOf(signup.courseId()),
            "",
            "AUTUMN",
            LocalDate.now().getYear()
        );
    }

    private String resolveCourseForExam(Exam exam) {
        Course c = courseService.findById(exam.courseId());
        if (c != null) {
            return c.courseCode() + " - " + c.courseTitle();
        }
        return "Course " + exam.courseId();
    }

    private String resolveExamGrade(Exam exam) {
        if (selectedStudent == null) {
            return "-";
        }
        var reg = examRegService.findByStudentAndExam(selectedStudent.id(), exam.id());
        return (reg != null && reg.grade() != null) ? reg.grade() : "-";
    }

    private String resolveExamStatus(Exam exam) {
        if (selectedStudent == null) {
            return "Not registered";
        }
        var reg = examRegService.findByStudentAndExam(selectedStudent.id(), exam.id());
        return reg != null ? "Registered" : "Not registered";
    }
}
