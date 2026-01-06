package ui;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import model.Course;
import model.Exam;
import model.Room;
import service.CourseService;
import service.ExamService;
import service.RoomService;
import ui.components.TableToolbar;
import ui.components.TableToolbarHandle;
import util.Dialogs;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Controller for the Exams management view (Admin).
 * Admins can create exam dates and select courses from dropdown.
 * Displays exams in a table with add/edit/delete operations.
 *
 * @author Jack Christian Lund
 */
public class ExamsController {

    @FXML private HBox toolbarHost;
    @FXML private HBox pagerHost;
    @FXML private Button btnPrev;
    @FXML private Button btnNext;
    @FXML private Label pageInfoLabel;
    @FXML private TableView<Exam> examTable;
    @FXML private TableColumn<Exam, String> idColumn;
    @FXML private TableColumn<Exam, String> courseColumn;
    @FXML private TableColumn<Exam, String> roomColumn;
    @FXML private TableColumn<Exam, String> examDateColumn;
    private final ExamService examService = new ExamService();
    private final CourseService courseService = new CourseService();
    private final RoomService roomService = new RoomService();
    private final ObservableList<Exam> backing = FXCollections.observableArrayList();

    private TableToolbarHandle toolbarHandle;

    // Paging state
    private int currentPage = 1;
    private final int pageSize = 25;
    private int totalItems = 0;

    private util.TablePager pager;

    // Current search query (empty means no filter)
    private String currentQuery = "";

    @FXML
    public void initialize() {
        examTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        // Set table columns
        idColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(String.format("%05d", cell.getValue().id())));
        courseColumn.setCellValueFactory(cell -> {
            int courseId = cell.getValue().courseId();
            Course course = courseService.findById(courseId);
            String text = (course != null) ? course.fullName() : ("#" + courseId);
            return new ReadOnlyStringWrapper(text);
        });
        roomColumn.setCellValueFactory(cell -> {
            int roomId = cell.getValue().roomId();
            Room room = roomService.findById(roomId);
            String text = (room != null) ? room.code() : ("#" + roomId);
            return new ReadOnlyStringWrapper(text);
        });
        examDateColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().examDate().toString()));

        examTable.setItems(backing);

        // Shared toolbar: Search, Reset, Refresh, Add exam
        toolbarHandle = TableToolbar.create(
            this::onSearchChanged,
            this::onResetRequested,
            this::refreshTable,
            "Add Exam",
            this::onAdd
        );
        if (toolbarHost != null) {
            toolbarHost.getChildren().setAll(toolbarHandle.node());
        }

        // Setup pager
        if (btnPrev != null && btnNext != null && pageInfoLabel != null) {
            pager = new util.TablePager(
                btnPrev,
                btnNext,
                pageInfoLabel,
                () -> currentPage,
                p -> currentPage = p,
                () -> totalItems,
                () -> pageSize,
                this::refreshTable
            );
        }

        // Initial load
        refreshTable();
    }

    private void refreshTable() {
        backing.clear();

        // Always fetch all exams and apply a simple in-memory filter.
        // Paging is then applied on the filtered list.
        java.util.List<Exam> all = examService.findAll();

        java.util.List<Exam> filtered;
        if (currentQuery == null || currentQuery.isBlank()) {
            filtered = all;
        } else {
            String q = currentQuery.toLowerCase();
            filtered = new java.util.ArrayList<>();
            for (Exam exam : all) {
                Course c = courseService.findById(exam.courseId());
                Room r = roomService.findById(exam.roomId());
                String courseText = c != null ? c.fullName().toLowerCase() : "";
                String roomText = r != null ? r.code().toLowerCase() : "";
                // Also include exam date and year so searches like "2024"
                // feel intuitive for admins when filtering.
                String dateText = exam.examDate() != null ? exam.examDate().toString().toLowerCase() : "";
                String yearText = exam.examDate() != null ? Integer.toString(exam.examDate().getYear()) : "";

                String haystack = String.join(" ", courseText, roomText, dateText, yearText);
                if (haystack.contains(q)) {
                    filtered.add(exam);
                }
            }
        }

        totalItems = filtered.size();

        int fromIndex = Math.max(0, (currentPage - 1) * pageSize);
        int toIndex = Math.min(filtered.size(), fromIndex + pageSize);
        if (fromIndex > toIndex) {
            fromIndex = 0;
            toIndex = Math.min(filtered.size(), pageSize);
            currentPage = 1;
        }

        if (fromIndex < toIndex) {
            backing.addAll(filtered.subList(fromIndex, toIndex));
        }

        if (pager != null) {
            pager.update(totalItems);
        }
    }

    // ---------- Toolbar callbacks ----------

    private void onSearchChanged(String newText) {
        String q = newText == null ? "" : newText.trim();
        currentQuery = q;
        refreshTable();
    }

    private void onResetRequested() {
        currentQuery = "";
        if (toolbarHandle != null) {
            toolbarHandle.clearSearch();
        }
        refreshTable();
    }

    private void onAdd() {
        Dialog<Exam> dialog = createExamDialog(null);
        Optional<Exam> result = dialog.showAndWait();
        result.ifPresent(exam -> {
            try {
                examService.create(exam);
                refreshTable();
            } catch (Exception ex) {
                Dialogs.error("Error", "Could not create exam.");
                ex.printStackTrace();
            }
        });
    }

    private void onEdit() {
        Exam selected = examTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Alert a = new Alert(Alert.AlertType.ERROR);
            a.setTitle("Error");
            a.setContentText("Please select an exam to edit.");
            a.showAndWait();
            return;
        }
        Dialog<Exam> dialog = createExamDialog(selected);
        Optional<Exam> result = dialog.showAndWait();
        result.ifPresent(exam -> {
            Exam updated = new Exam(selected.id(), exam.courseId(), exam.roomId(), exam.examDate());
            try {
                examService.update(updated);
                refreshTable();
            } catch (Exception ex) {
                Dialogs.error("Error", "Could not update exam.");
                ex.printStackTrace();
            }
        });
    }

    private void onDelete() {
        Exam selected = examTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Alert a = new Alert(Alert.AlertType.ERROR);
            a.setTitle("Error");
            a.setContentText("Please select an exam to delete.");
            a.showAndWait();
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm");
        confirm.setContentText("Delete exam id " + selected.id() + "?");
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                examService.delete(selected.id());
                refreshTable();
            } catch (Exception ex) {
                Dialogs.error("Error", "Could not delete exam.");
                ex.printStackTrace();
            }
        }
    }

    private Dialog<Exam> createExamDialog(Exam initial) {
        Dialog<Exam> dialog = new Dialog<>();
        dialog.setTitle(initial == null ? "Add Exam" : "Edit Exam");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);

        // Load all courses for selection
        ObservableList<Course> courses;
        try {
            courses = FXCollections.observableArrayList(
                    courseService.getCoursesPage(1, Integer.MAX_VALUE, null, "code", true));
        } catch (Exception e) {
            courses = FXCollections.observableArrayList();
        }

        ComboBox<Course> courseCombo = new ComboBox<>(courses);
        courseCombo.setPrefWidth(300);
        courseCombo.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Course c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? "" : c.fullName());
            }
        });
        courseCombo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Course c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? "" : c.fullName());
            }
        });

        if (initial != null) {
            int targetId = initial.courseId();
            for (Course c : courses) {
                if (c.id() == targetId) {
                    courseCombo.setValue(c);
                    break;
                }
            }
        } else if (!courses.isEmpty()) {
            courseCombo.setValue(courses.get(0));
        }

        DatePicker datePicker = new DatePicker();

        // When a course is selected, compute the legal exam window based on
        // its semester and year, and choose a sensible default date.
        courseCombo.valueProperty().addListener((obs, oldCourse, newCourse) -> {
            if (newCourse == null) {
                datePicker.setValue(null);
                return;
            }
            LocalDate suggested = suggestExamDateForCourse(newCourse, initial);
            datePicker.setValue(suggested);
        });

        // Initialize datePicker value for the initial state
        Course initialCourse = courseCombo.getValue();
        if (initialCourse != null) {
            datePicker.setValue(suggestExamDateForCourse(initialCourse, initial));
        }

        // Load all rooms for selection
        ObservableList<Room> rooms;
        try {
            rooms = FXCollections.observableArrayList(roomService.findAll());
        } catch (Exception e) {
            rooms = FXCollections.observableArrayList();
        }

        ComboBox<Room> roomCombo = new ComboBox<>(rooms);
        roomCombo.setPrefWidth(200);
        roomCombo.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Room r, boolean empty) {
                super.updateItem(r, empty);
                setText(empty || r == null ? "" : r.code());
            }
        });
        roomCombo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Room r, boolean empty) {
                super.updateItem(r, empty);
                setText(empty || r == null ? "" : r.code());
            }
        });

        if (initial != null) {
            int initialRoomId = initial.roomId();
            for (Room r : rooms) {
                if (r.id() == initialRoomId) {
                    roomCombo.setValue(r);
                    break;
                }
            }
        } else if (!rooms.isEmpty()) {
            roomCombo.setValue(rooms.get(0));
        }

        grid.add(new Label("Course:"), 0, 0);
        grid.add(courseCombo, 1, 0);
        grid.add(new Label("Room:"), 0, 1);
        grid.add(roomCombo, 1, 1);
        grid.add(new Label("Exam Date:"), 0, 2);
        grid.add(datePicker, 1, 2);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Validate that the chosen date is within the legal exam window
        // for the selected course before accepting OK.
        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            Course selectedCourse = courseCombo.getValue();
            LocalDate chosenDate = datePicker.getValue();

            if (selectedCourse == null || chosenDate == null) {
                showError("Missing data", "Course and exam date must be selected.");
                event.consume();
                return;
            }

            LocalDate[] window = examWindowForCourse(selectedCourse);
            LocalDate start = window[0];
            LocalDate end = window[1];
            if (chosenDate.isBefore(start) || chosenDate.isAfter(end)) {
                showError("Invalid exam date",
                    "For this course the legal exam period is from " + start + " to " + end + ".");
                event.consume();
            }
        });

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                Course selectedCourse = courseCombo.getValue();
                Room selectedRoom = roomCombo.getValue();
                if (selectedCourse == null || selectedRoom == null || datePicker.getValue() == null) {
                    return null;
                }
                int examId = initial == null ? 0 : initial.id();
                return new Exam(examId, selectedCourse.id(), selectedRoom.id(), datePicker.getValue());
            }
            return null;
        });

        return dialog;
    }

    /**
     * Suggests an exam date for a given course and existing exam.
     *
     * Rules:
     * - For new exams: first legal date in the semester window
     *   (spring: 15 May; autumn: 15 November) of semesterYear.
     * - For editing existing exams: keep the current date if it is
     *   still inside the legal window, otherwise move to the first
     *   legal date.
     */
    private LocalDate suggestExamDateForCourse(Course course, Exam existingExam) {
        LocalDate[] window = examWindowForCourse(course);
        LocalDate start = window[0];
        LocalDate end = window[1];

        if (existingExam != null && existingExam.examDate() != null) {
            LocalDate current = existingExam.examDate();
            if (!current.isBefore(start) && !current.isAfter(end)) {
                return current;
            }
        }

        return start;
    }

    /**
     * Returns the legal exam window [start, end] for a course based on
     * its semester and year.
     * Spring: 15 May - 23 June
     * Autumn: 15 November - 23 December
     */
    private LocalDate[] examWindowForCourse(Course course) {
        String sem = course.semester();
        int year = course.semesterYear();

        if ("AUTUMN".equalsIgnoreCase(sem)) {
            return new LocalDate[] {
                LocalDate.of(year, 11, 15),
                LocalDate.of(year, 12, 23)
            };
        }

        // Default to spring window
        return new LocalDate[] {
            LocalDate.of(year, 5, 15),
            LocalDate.of(year, 6, 23)
        };
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

