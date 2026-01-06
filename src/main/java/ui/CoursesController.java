package ui;

import auth.Session;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.GridPane;
import javafx.util.Duration;
import javafx.util.StringConverter;
import model.Course;
import model.Teacher;
import service.CourseService;
import ui.components.TableToolbar;
import ui.components.TableToolbarHandle;
import util.Dialogs;
import util.Log;
import util.SortMapper;
import util.TablePager;
import dao.AccountDao;
import dao.impl.AccountDaoJdbc;
import dao.TeacherDao;
import dao.impl.TeacherDaoJdbc;

import java.util.List;
import java.util.Map;

/**
 * Controller for managing courses in the admin UI.
 * Responsibilities:
 * - Display paginated, sortable, and searchable list of courses
 * - Provide UI for adding, editing, and deleting courses
 * - Integrate with CourseService for business logic
 * 
 * @author Viktor Eliassen
 */

public class CoursesController {

// ---------- FXML ----------
@FXML private HBox toolbarHost;

@FXML private Button btnPrev;
@FXML private Button btnNext;
@FXML private Label pageInfoLabel;

@FXML private TableView<Course> courseTable;
@FXML private TableColumn<Course, String> codeColumn;
@FXML private TableColumn<Course, String> titleColumn;
@FXML private TableColumn<Course, Integer> creditsColumn;
@FXML private TableColumn<Course, String> teacherColumn;
@FXML private TableColumn<Course, String> semesterColumn;
@FXML private TableColumn<Course, String> semesterYearColumn;


// ---------- Services & backing data ----------
private final CourseService courseService = new CourseService();
private final AccountDao accountDao = new AccountDaoJdbc();
private final TeacherDao teacherDao = new TeacherDaoJdbc();
private final ObservableList<Course> backing = FXCollections.observableArrayList();

// ---------- View state ----------
private int pageSize = 25;
private int currentPage = 1;
private int totalCourses = 0;

private String currentQuery = "";
private String orderBy = "code";
private boolean ascending = true;

// Search debounce
private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(450));
private int searchSeq = 0;

// Pager + Toolbar handles
private TablePager pager;
private TableToolbarHandle toolbarHandle;

// ---------- Init ----------
@FXML
private void initialize() {
    initColumns();

    courseTable.setItems(backing);
    courseTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
    courseTable.setPlaceholder(new Label("No courses to display"));
    codeColumn.setReorderable(false);
    titleColumn.setReorderable(false);
    creditsColumn.setReorderable(false);

    // Sort hooks
    courseTable.getSortOrder().addListener(
        (javafx.collections.ListChangeListener<TableColumn<Course, ?>>) change -> applySortFromHeaderAndReload()
    );
    codeColumn.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
    titleColumn.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
    creditsColumn.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());

    // Toolbar
    toolbarHandle = TableToolbar.create(
            this::onSearchChanged,
            this::onResetRequested,
            this::reloadPage,
            "Create Course",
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
            () -> totalCourses,
            () -> pageSize
    );

    btnPrev.setOnAction(e -> pager.goPrev());
    btnNext.setOnAction(e -> pager.goNext());

    // Context menu for edit/delete
    courseTable.setRowFactory(tv -> {
        TableRow<Course> row = new TableRow<>();
        var edit = new MenuItem("Edit…");
        var del = new MenuItem("Delete…");
        var menu = new ContextMenu(edit, del);

        edit.setOnAction(e -> { Course c = row.getItem(); if (c != null) handleEditCourse(c); });
        del.setOnAction(e -> { Course c = row.getItem(); if (c != null) handleDeleteCourse(c); });

        row.contextMenuProperty().bind(
                javafx.beans.binding.Bindings.when(row.emptyProperty()).then((ContextMenu)null).otherwise(menu)
        );
        return row;
    });

    // Initial load
    reloadPage();
}

// ---------- Columns ----------
private void initColumns() {
    codeColumn.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().courseCode()));
    titleColumn.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().courseTitle()));
    creditsColumn.setCellValueFactory(d -> new javafx.beans.property.SimpleIntegerProperty(d.getValue().credits()).asObject());
    teacherColumn.setCellValueFactory(d -> {
        int teacherId = d.getValue().teacherId();
        if (teacherId <= 0) {
            return new ReadOnlyStringWrapper("-");
        }

        try {
            // For simplicity and to keep the DAO interface unchanged, use findAll
            // and resolve the teacher in-memory. The teachers table is small in
            // this educational demo and this approach keeps the code beginner-friendly.
            List<Teacher> teachers = teacherDao.findAll();
            Teacher match = null;
            for (Teacher t : teachers) {
                if (t.id() == teacherId) {
                    match = t;
                    break;
                }
            }

            if (match == null || match.accountId() <= 0) {
                return new ReadOnlyStringWrapper(String.valueOf(teacherId));
            }

            var account = accountDao.findById(match.accountId());
            if (account != null && account.username() != null && !account.username().isBlank()) {
                return new ReadOnlyStringWrapper(account.username());
            }

            // Fallback to human readable name or the raw id
            String name = match.fullName();
            return new ReadOnlyStringWrapper(name != null && !name.isBlank() ? name : String.valueOf(teacherId));
        } catch (Exception e) {
            return new ReadOnlyStringWrapper(String.valueOf(teacherId));
        }
    });
    semesterColumn.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().semester()));
    semesterYearColumn.setCellValueFactory(d -> new ReadOnlyStringWrapper(String.valueOf(d.getValue().semesterYear())));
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
    toolbarHandle.clearSearch();
    courseTable.getSortOrder().clear();
    currentQuery = "";
    orderBy = "code";
    ascending = true;
    reloadPage();
}

private void onAddRequested() {
    Course course = showCourseDialog(null);
    if (course == null) return;

    try {
        Course created = courseService.createCourse(
            course.credits(),
            course.teacherId(),
            course.courseCode(),
            course.courseTitle(),
            course.semester(),
            course.semesterYear()
        );
        if (created != null) {
            reloadPage();
            Dialogs.info("Course Created", "Course " + created.courseCode() + " created successfully.");
        } else {
            Dialogs.info("Create Failed", "The course could not be created. The course code might already exist.");
        }
    } catch (Exception ex) {
        ex.printStackTrace();
        Dialogs.error("Error", "Could not create course.");
    }
}

// ---------- Sorting ----------
private void applySortFromHeaderAndReload() {
    var mapped = SortMapper.map(
        courseTable,
        "course_code",
        true,
        Map.of(
            "Code", "course_code",
            "Title", "title",
            "Credits", "credits"
        )
    );
    orderBy = mapped.getKey();
    ascending = mapped.getValue();
    reloadPage();
}

// ---------- Data ----------
private void reloadPage() {
    try {
        totalCourses = courseService.countCourses(currentQuery);
        int totalPages = Math.max(1, (int)Math.ceil((double)totalCourses / pageSize));
        if (currentPage > totalPages) currentPage = totalPages;
        if (currentPage < 1) currentPage = 1;

        var rows = courseService.getCoursesPage(currentPage, pageSize, currentQuery, orderBy, ascending);
        backing.setAll(rows);

        pager.update(totalCourses);
    } catch (Exception ex) {
        Log.error("Failed to load courses page: " + ex.getMessage());
        ex.printStackTrace();
        Dialogs.error("Error", "Could not load courses.");
    }
}

// ---------- CRUD ----------
private void handleEditCourse(Course c) {
    Course updated = showCourseDialog(c);
    if (updated == null) return;

    try {
        boolean ok = courseService.updateCourse(updated);
        if (ok) {
            var acc = Session.getCurrentAccount();
            String base = (acc != null && acc.username() != null && !acc.username().isBlank()) ? acc.username() : "admin";
            String adminUser = "admin:" + base;
            Log.audit(adminUser, "COURSE_UI", "EDIT", "Admin " + adminUser + " edited course: " + updated.courseCode() + " - " + updated.courseTitle() + " (ID: " + updated.id() + ")");
            reloadPage();
        } else {
            Dialogs.info("Update Failed", "Could not update course.");
        }
    } catch (Exception ex) {
        Log.error("Failed to update course " + updated.courseCode() + " (ID: " + updated.id() + "): " + ex.getMessage());
        ex.printStackTrace();
        Dialogs.error("Error", "Could not update course.");
    }
}

private void handleDeleteCourse(Course c) {
    if (!Dialogs.confirmDeleteByName(c)) return;

    try {
        boolean ok = courseService.deleteCourse(c.id());
        if (ok) {
            var acc = Session.getCurrentAccount();
            String base = (acc != null && acc.username() != null && !acc.username().isBlank()) ? acc.username() : "admin";
            String adminUser = "admin:" + base;
            Log.audit(adminUser, "COURSE_UI", "DELETE_CONFIRMED", "Admin " + adminUser + " confirmed deletion of: " + c.courseCode() + " - " + c.courseTitle());
            reloadPage();
        } else {
            Dialogs.info("Delete Failed", "Could not delete course.");
        }
    } catch (Exception ex) {
        Log.error("Failed to delete course " + c.courseCode() + " (ID: " + c.id() + "): " + ex.getMessage());
        ex.printStackTrace();
        Dialogs.error("Error", "Could not delete course.");
    }
}

// ------------------------------
// Inline Add/Edit Dialog
// ------------------------------
private Course showCourseDialog(Course existing) {
    Dialog<Course> dlg = new Dialog<>();
    dlg.setTitle(existing == null ? "Add Course" : "Edit Course");
    dlg.setHeaderText(existing == null ? "Enter new course details" : "Edit course details");

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(10);

    TextField codeField = new TextField();
    codeField.setPromptText("Course code");
    if (existing != null) codeField.setText(existing.courseCode());
    codeField.setDisable(existing != null); // cannot edit code when editing

    TextField titleField = new TextField();
    titleField.setPromptText("Title");
    if (existing != null) titleField.setText(existing.courseTitle());

    TextField creditsField = new TextField();
    creditsField.setPromptText("Credits");
    if (existing != null) creditsField.setText(String.valueOf(existing.credits()));

    // Semester (SPRING/AUTUMN) and year are stored on the course so
    // that registration deadlines can be enforced consistently.
    ComboBox<String> semesterCombo = new ComboBox<>();
    semesterCombo.getItems().addAll("SPRING", "AUTUMN");
    if (existing != null && existing.semester() != null && !existing.semester().isBlank()) {
        semesterCombo.setValue(existing.semester());
    } else {
        semesterCombo.setValue("AUTUMN");
    }

    TextField yearField = new TextField();
    yearField.setPromptText("Year (e.g. 2025)");
    if (existing != null) {
        yearField.setText(String.valueOf(existing.semesterYear()));
    } else {
        yearField.setText(String.valueOf(java.time.LocalDate.now().getYear()));
    }

    // Teacher selection via ComboBox with optional "No teacher" entry
    ComboBox<Teacher> teacherCombo = new ComboBox<>();
    teacherCombo.setEditable(false);

    TeacherDao teacherDao = new TeacherDaoJdbc();
    ObservableList<Teacher> teachers = FXCollections.observableArrayList();
    // First entry: no teacher assigned
    teachers.add(null);
    try {
        teachers.addAll(teacherDao.findAll());
    } catch (Exception ignored) {
        // If teacher loading fails, keep only the "No teacher" option
    }
    teacherCombo.setItems(teachers);

    teacherCombo.setConverter(new StringConverter<>() {
        @Override
        public String toString(Teacher t) {
            if (t == null) {
                return "No teacher (unassigned)";
            }
            String name = t.fullName();
            return name + " (id=" + t.id() + ")";
        }

        @Override
        public Teacher fromString(String s) {
            // Not used because combo is not editable
            return null;
        }
    });

    // Pre-select teacher if editing, otherwise "No teacher"
    if (existing != null && existing.teacherId() > 0) {
        int existingTeacherId = existing.teacherId();
        for (Teacher t : teachers) {
            if (t != null && t.id() == existingTeacherId) {
                teacherCombo.getSelectionModel().select(t);
                break;
            }
        }
        if (teacherCombo.getSelectionModel().isEmpty()) {
            teacherCombo.getSelectionModel().selectFirst();
        }
    } else {
        teacherCombo.getSelectionModel().selectFirst();
    }

    grid.add(new Label("Code:"), 0, 0);
    grid.add(codeField, 1, 0);
    grid.add(new Label("Title:"), 0, 1);
    grid.add(titleField, 1, 1);
    grid.add(new Label("Credits:"), 0, 2);
    grid.add(creditsField, 1, 2);
    grid.add(new Label("Semester:"), 0, 3);
    grid.add(semesterCombo, 1, 3);
    grid.add(new Label("Semester year:"), 0, 4);
    grid.add(yearField, 1, 4);
    grid.add(new Label("Teacher:"), 0, 5);
    grid.add(teacherCombo, 1, 5);

    Label error = new Label();
    error.setStyle("-fx-text-fill: red;");
    grid.add(error, 0, 6, 2, 1);

    dlg.getDialogPane().setContent(grid);
    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    Button okBtn = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
    okBtn.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
        String title = titleField.getText().trim();
        String creditsStr = creditsField.getText().trim();
        String code = codeField.getText().trim();
        String sem = semesterCombo.getValue();
        String yearStr = yearField.getText().trim();

        if ((existing == null && code.isEmpty()) || title.isEmpty() || creditsStr.isEmpty()
                || sem == null || sem.isBlank() || yearStr.isEmpty()) {
            error.setText("Code, Title, Credits, Semester, and Year are required.");
            event.consume();
            return;
        }

        try {
            int credits = Integer.parseInt(creditsStr);
            if (credits <= 0) throw new NumberFormatException();
            int year = Integer.parseInt(yearStr);
            if (year < 2000 || year > 2100) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            error.setText("Credits must be > 0 and year must be between 2000 and 2100.");
            event.consume();
        }
    });

    dlg.setResultConverter(bt -> {
        if (bt == ButtonType.OK) {
            int credits = Integer.parseInt(creditsField.getText().trim());
            int year = Integer.parseInt(yearField.getText().trim());
            String sem = semesterCombo.getValue();
            Teacher selected = teacherCombo.getSelectionModel().getSelectedItem();
            int teacherId = (selected == null) ? 0 : selected.id();
            if (existing == null) {
                return new Course(0, credits, teacherId, codeField.getText().trim(), titleField.getText().trim(), sem, year);
            } else {
                return new Course(existing.id(), credits, teacherId, existing.courseCode(), titleField.getText().trim(), sem, year);
            }
        }
        return null;
    });

    return dlg.showAndWait().orElse(null);
}

private void showAlert(Alert.AlertType type, String header, String content) {
    Alert alert = new Alert(type);
    alert.setHeaderText(header);
    alert.setContentText(content);
    alert.showAndWait();
}


}
