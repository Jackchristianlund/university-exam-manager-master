package ui;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import auth.Session;
import dao.AccountDao;
import dao.impl.AccountDaoJdbc;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import model.Teacher;
import service.AdminService;
import ui.components.TableToolbar;
import ui.components.TableToolbarHandle;
import util.Dialogs;
import util.Log;
import util.SortMapper;
import util.TablePager;

/**
 * TeacherController — Admin screen for managing teachers.
 *
 * Responsibilities
 * • Table with server-paging (1-based) and JavaFX 3-state header sorting
 * • Shared toolbar: Search (debounced), Reset, Refresh, Add teacher
 * • CRUD via util.Dialogs; data via AdminService (no DB logic here)
 * • Sort mapping via SortMapper; paging via TablePager
 * @author Kinga Dorota Dinter
 *
 */
public class TeacherController {

    // ---------- FXML ----------
    @FXML private HBox toolbarHost;

    @FXML private Button btnPrev;
    @FXML private Button btnNext;
    @FXML private Label  pageInfoLabel;

    @FXML private TableView<Teacher>            teachersTable;
    @FXML private TableColumn<Teacher, String>  colUsername;
    @FXML private TableColumn<Teacher, String>  colFirst;
    @FXML private TableColumn<Teacher, String>  colLast;
    @FXML private TableColumn<Teacher, String>  colEmail;

    // ---------- Services & backing data ----------
    private final AdminService adminService = new AdminService();
    private final AccountDao accountDao = new AccountDaoJdbc();
    private final ObservableList<Teacher> backing = FXCollections.observableArrayList();

    // Cache of account id to username for the current page to avoid
    // repeated database lookups when rendering the username column.
    private Map<Integer, String> usernameCache = Collections.emptyMap();

    // ---------- View state ----------
    private int pageSize     = 25;
    private int currentPage  = 1;
    private int totalTeachers = 0;

    private String  currentQuery = "";
    private String  orderBy      = "first_name";
    private boolean ascending    = true;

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

        teachersTable.setItems(backing);
        teachersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        teachersTable.setPlaceholder(new Label("No teachers to display"));
        colUsername.setReorderable(false);
        colFirst.setReorderable(false);
        colLast.setReorderable(false);
        colEmail.setReorderable(false);

        // Sort hooks
        teachersTable.getSortOrder().addListener(
            (javafx.collections.ListChangeListener<TableColumn<Teacher, ?>>) change -> applySortFromHeaderAndReload()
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
                "Add Teacher",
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
                () -> totalTeachers,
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

        // Context menu
        teachersTable.setRowFactory(tv -> {
            TableRow<Teacher> row = new TableRow<>();
            var edit = new MenuItem("Edit…");
            var resetPw = new MenuItem("Reset password…");
            var del  = new MenuItem("Delete…");
            var menu = new ContextMenu(edit, resetPw, del);

            edit.setOnAction(e -> { Teacher s = row.getItem(); if (s != null) handleEditTeacher(s); });
            resetPw.setOnAction(e -> { Teacher s = row.getItem(); if (s != null) handleResetPassword(s); });
            del.setOnAction(e -> { Teacher s = row.getItem(); if (s != null) handleDeleteTeacher(s); });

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
    }
    
    private String resolveUsername(Teacher s) {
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
        teachersTable.getSortOrder().clear();
        
        // Clear server query
        currentQuery = "";
        
        // Re-apply server defaults (robust if header ends up NONE)
        orderBy   = "first_name";
        ascending = true;
        reloadPage(); // keep current page
    }

    private void onAddRequested() {
        var result = Dialogs.addTeacherDialog();
        if (result.isEmpty()) return;

        var s = result.get();
        try {
            var created = adminService.createTeacherWithAccount(s.firstName(), s.lastName(), s.department(), s.email());
            if (created != null) {
                reloadPage();
                Dialogs.showCreatedCredentialsTeacher(created.username(), created.initialPassword());
            } else {
                Dialogs.info("Create failed", "The teacher could not be created.");
            }
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not create teacher.");
            ex.printStackTrace();
        }
    }

    // ---------- Sorting ----------
    private void applySortFromHeaderAndReload() {
        var mapped = SortMapper.map(
            teachersTable,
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
            totalTeachers = adminService.countTeacher(currentQuery);

            int totalPages = Math.max(1, (int) Math.ceil((double) totalTeachers / pageSize));
            if (currentPage > totalPages) currentPage = totalPages;
            if (currentPage < 1) currentPage = 1;

            var rows = adminService.getTeacherPage(currentPage, pageSize, currentQuery, orderBy, ascending);

            // Build a per-page username cache so the username column can be
            // rendered without triggering a database lookup for each row.
            Map<Integer, String> map = new HashMap<>();
            for (Teacher s : rows) {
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

            pager.update(totalTeachers);
        } catch (Exception ex) {
            Log.error("Failed to load teachers page: " + ex.getMessage());
            Dialogs.error("Error", "Could not load teachers page.");
            ex.printStackTrace();
        }
    }

    // ---------- CRUD ----------
    private void handleEditTeacher(Teacher s) {
        var result = Dialogs.editTeacherDialog(s);
        if (result.isEmpty()) return;

        var updated = result.get();
        try {
            boolean ok = adminService.updateTeacher(updated);
            if (ok) {
                var acc = Session.getCurrentAccount();
                String base = (acc != null && acc.username() != null && !acc.username().isBlank()) ? acc.username() : "admin";
                String adminUser = "admin:" + base;
                Log.audit(adminUser, "TEACHER_UI", "EDIT", "Admin " + adminUser + " edited teacher: " + updated.firstName() + " " + updated.lastName() + " (ID: " + updated.id() + ")");
                // Reload the current page so we pick up normalized names
                reloadPage();
            } else {
                Dialogs.info("Update failed", "The teacher could not be updated.");
            }
        } catch (Exception ex) {
            Log.error("Failed to update teacher " + updated.firstName() + " " + updated.lastName() + " (ID: " + updated.id() + "): " + ex.getMessage());
            Dialogs.error("Error", "Could not update teacher.");
            ex.printStackTrace();
        }
    }

    private void handleDeleteTeacher(Teacher s) {
        if (!Dialogs.confirmDeleteByLastName(s)) return;

        try {
            boolean ok = adminService.deleteTeacher(s.id());
            if (ok) {
                var acc = Session.getCurrentAccount();
                String base = (acc != null && acc.username() != null && !acc.username().isBlank()) ? acc.username() : "admin";
                String adminUser = "admin:" + base;
                Log.audit(adminUser, "TEACHER_UI", "DELETE_CONFIRMED", "Admin " + adminUser + " confirmed deletion of: " + s.firstName() + " " + s.lastName());
                reloadPage();
            } else {
                Dialogs.info("Delete failed", "The teacher could not be deleted.");
            }
        } catch (Exception ex) {
            Log.error("Failed to delete teacher " + s.firstName() + " " + s.lastName() + " (ID: " + s.id() + "): " + ex.getMessage());
            Dialogs.error("Error", "Could not delete teacher.");
            ex.printStackTrace();
        }
    }

    private void handleResetPassword(Teacher s) {
        int accountId = s.accountId();
        if (accountId <= 0) {
            Dialogs.info("No account", "This teacher does not have a linked login account.");
            return;
        }

        // Look up the username by account id.
        String username;
        try {
            var acc = accountDao.findById(accountId);
            if (acc == null) {
                Dialogs.info("No account", "Could not find an account for this teacher.");
                return;
            }
            username = acc.username();
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not look up account for this teacher.");
            ex.printStackTrace();
            return;
        }
        boolean confirmed = Dialogs.confirmUsernameForReset(username);
        if (!confirmed) {
            return;
        }

        try {
            String newPassword = adminService.resetTeacherPassword(username);
            if (newPassword != null) {
                Dialogs.showCreatedCredentialsTeacher(username, newPassword);
            } else {
                Dialogs.info("Reset failed", "Could not reset password for this user.");
            }
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not reset password.");
            ex.printStackTrace();
        }
    }

    // ---------- Utils ----------
    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "-" : s;
    }
}
