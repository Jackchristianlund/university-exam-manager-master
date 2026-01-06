package ui;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import service.StatisticsService;
import service.StatisticsService.GradeStatsRow;
import ui.components.TableToolbar;
import ui.components.TableToolbarHandle;
import util.TablePager;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/**
 * StatisticsController – displays anonymous grade distribution statistics
 * 
 * Features:
 * - Filter by course and/or exam date
 * - Shows grade distribution (A, B, C, D, E, F, No grade)
 * - Privacy threshold: hides rows with fewer than N students (configurable)
 * - Accessible to all roles (Admin, Teacher, Student)
 * 
 * @author Kinga Dorota Dinter
 */
public class StatisticsController {

    @FXML private HBox toolbarHost;
    @FXML private HBox pagerHost;
    @FXML private Button btnPrev;
    @FXML private Button btnNext;
    @FXML private Label pageInfoLabel;
    @FXML private TableView<GradeStatsRow> statsTable;
    @FXML private TableColumn<GradeStatsRow, String> colCourse;
    @FXML private TableColumn<GradeStatsRow, String> colDate;
    @FXML private TableColumn<GradeStatsRow, Number> colTotal;
    @FXML private TableColumn<GradeStatsRow, Number> colA;
    @FXML private TableColumn<GradeStatsRow, Number> colB;
    @FXML private TableColumn<GradeStatsRow, Number> colC;
    @FXML private TableColumn<GradeStatsRow, Number> colD;
    @FXML private TableColumn<GradeStatsRow, Number> colE;
    @FXML private TableColumn<GradeStatsRow, Number> colF;
    @FXML private TableColumn<GradeStatsRow, Number> colNoGrade;

    private final StatisticsService statsService = new StatisticsService();
    
    private TableToolbarHandle toolbarHandle;

    // Paging state
    private int currentPage = 1;
    private final int pageSize = 25;
    private int totalItems = 0;

    private TablePager pager;
    private List<GradeStatsRow> currentStats = List.of();

    // Current free-text query from the toolbar (optional extra filter)
    private String currentQuery = "";

    private int minCohort = 3; // Privacy threshold - hide stats with fewer students

    @FXML
    private void initialize() {
        loadMinCohortFromConfig();
        setupColumns();
        setupToolbarAndPager();
        refresh();
    }

    /**
     * Load minCohort threshold from application.properties
     */
    private void loadMinCohortFromConfig() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                String value = props.getProperty("statistics.minCohort");
                if (value != null) {
                    minCohort = Integer.parseInt(value.trim());
                }
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("Could not load statistics.minCohort from config, using default: " + minCohort);
        }
    }

    /**
     * Setup table columns to display grade distribution
     */
    private void setupColumns() {
        colCourse.setCellValueFactory(f -> 
            new SimpleStringProperty(f.getValue().courseCode + " " + f.getValue().courseTitle));
        
        colDate.setCellValueFactory(f -> 
            new SimpleStringProperty(f.getValue().examDate.toString()));
        
        colTotal.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().totalStudents));
        
        colA.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().gradeCounts.getOrDefault("A", 0)));
        
        colB.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().gradeCounts.getOrDefault("B", 0)));
        
        colC.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().gradeCounts.getOrDefault("C", 0)));
        
        colD.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().gradeCounts.getOrDefault("D", 0)));
        
        colE.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().gradeCounts.getOrDefault("E", 0)));
        
        colF.setCellValueFactory(f -> 
            new SimpleIntegerProperty(f.getValue().gradeCounts.getOrDefault("F", 0)));
        
        colNoGrade.setCellValueFactory(f -> {
            int total = f.getValue().totalStudents;
            int graded = f.getValue().gradeCounts.values().stream().mapToInt(Integer::intValue).sum();
            return new SimpleIntegerProperty(total - graded);
        });
    }

    /**
     * Setup shared search toolbar and pager controls to match admin list views.
     */
    private void setupToolbarAndPager() {
        // Shared toolbar (search + reset + refresh, no Add action)
        toolbarHandle = TableToolbar.create(
            this::onSearchChanged,
            this::onResetFromToolbar,
            this::refresh,
            null,
            null
        );
        if (toolbarHost != null) {
            toolbarHost.getChildren().setAll(toolbarHandle.node());
        }

        // Pager
        if (btnPrev != null && btnNext != null && pageInfoLabel != null) {
            pager = new TablePager(
                btnPrev,
                btnNext,
                pageInfoLabel,
                () -> currentPage,
                p -> currentPage = p,
                () -> totalItems,
                () -> pageSize,
                this::refresh
            );
        }
    }

    private void onSearchChanged(String newText) {
        String q = newText == null ? "" : newText.trim();
        currentQuery = q;
        refresh();
    }

    private void onResetFromToolbar() {
        currentQuery = "";
        if (toolbarHandle != null) {
            toolbarHandle.clearSearch();
        }
        refresh();
    }

    /**
     * Create a display name map for courses
     */
    /**
     * Refresh statistics based on current filters
     */
    @FXML
    private void refresh() {
        // No course/date filters any more; free-text search is handled above.
        List<GradeStatsRow> stats = statsService.getStats(null, null);

        // Apply privacy threshold: filter out rows with total < minCohort
        List<GradeStatsRow> filtered = new ArrayList<>();
        for (GradeStatsRow row : stats) {
            if (row.totalStudents >= minCohort) {
                filtered.add(row);
            }
        }

        // Optional free-text filter across course code/title and exam date/year
        if (currentQuery != null && !currentQuery.isBlank()) {
            String q = currentQuery.toLowerCase();
            List<GradeStatsRow> tmp = new ArrayList<>();
            for (GradeStatsRow row : filtered) {
                String courseText = (row.courseCode + " " + row.courseTitle).toLowerCase();
                String dateText = row.examDate != null ? row.examDate.toString().toLowerCase() : "";
                String yearText = row.examDate != null ? Integer.toString(row.examDate.getYear()) : "";
                String haystack = (courseText + " " + dateText + " " + yearText).toLowerCase();
                if (haystack.contains(q)) {
                    tmp.add(row);
                }
            }
            filtered = tmp;
        }

        currentStats = filtered;
        totalItems = currentStats.size();

        int fromIndex = Math.max(0, (currentPage - 1) * pageSize);
        int toIndex = Math.min(currentStats.size(), fromIndex + pageSize);
        if (fromIndex > toIndex) {
            fromIndex = 0;
            toIndex = Math.min(currentStats.size(), pageSize);
            currentPage = 1;
        }

        if (fromIndex < toIndex) {
            statsTable.setItems(FXCollections.observableArrayList(currentStats.subList(fromIndex, toIndex)));
        } else {
            statsTable.setItems(FXCollections.observableArrayList());
        }

        if (pager != null) {
            pager.update(totalItems);
        }
    }

    // No separate reset button in the view any more; the toolbar's
    // reset simply clears the search and reloads all statistics via refresh().
}
