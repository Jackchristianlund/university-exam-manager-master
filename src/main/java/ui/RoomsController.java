// JavaFX controller for managing rooms in the UI.
// Will be wired to a corresponding RoomsView.fxml later.
package ui;

import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import dao.AccountDao;
import dao.impl.AccountDaoJdbc;
import model.Room;
import service.RoomService;
import ui.components.TableToolbar;
import ui.components.TableToolbarHandle;
import util.Dialogs;
import util.SortMapper;
import util.TablePager;

import java.util.Map;

/**
 * StudentsController — Admin screen for managing rooms.
 *
 * Responsibilities
 * • Table with server-paging (1-based) and JavaFX 3-state header sorting
 * • Shared toolbar: Search (debounced), Reset, Refresh, Add student
 * • CRUD via util.Dialogs; data via roomService (no DB logic here)
 * • Sort mapping via SortMapper; paging via TablePager
 *
 * Notes
 * • Search >= 2 chars triggers fetch; blank resets; debounce prevents DB spam
 * • Reset keeps current page, clears search both visually and logically
 * • UI only — no model or DB logic here
 *
 * @author Anh Alexander Le
 */
public class RoomsController {

    // ---------- FXML ----------
    @FXML private HBox toolbarHost;

    @FXML private Button btnPrev;
    @FXML private Button btnNext;
    @FXML private Label  pageInfoLabel;

    @FXML private TableView<Room>             roomsTable;
    @FXML private TableColumn<Room, String>   colCode;
    @FXML private TableColumn<Room, String>   colName;
    @FXML private TableColumn<Room, Integer>  colCapacity;


    // ---------- Services & backing data ----------
    private final RoomService roomService = new RoomService();
    private final ObservableList<Room> backing = FXCollections.observableArrayList();

    // ---------- View state ----------
    private int pageSize     = 25;
    private int currentPage  = 1;
    private int totalRooms = 0;

    private String  currentQuery = "";
    private String  orderBy      = "room_name";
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

        roomsTable.setItems(backing);
        roomsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        roomsTable.setPlaceholder(new Label("No rooms to display"));
        colCode.setReorderable(false);
        colName.setReorderable(false);
        colCapacity.setReorderable(false);

        // Sort hooks
        roomsTable.getSortOrder().addListener(
            (javafx.collections.ListChangeListener<TableColumn<Room, ?>>) change -> applySortFromHeaderAndReload()
        );
        colCode.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
        colName.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());
        colCapacity.sortTypeProperty().addListener((o, ov, nv) -> applySortFromHeaderAndReload());

        // Toolbar
        toolbarHandle = TableToolbar.create(
                this::onSearchChanged,
                this::onResetRequested,
                this::reloadPage,
                "Add Room",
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
                () -> totalRooms,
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
        roomsTable.setRowFactory(tv -> {
            TableRow<Room> row = new TableRow<>();
            var edit = new MenuItem("Edit…");
            var del  = new MenuItem("Delete…");
            var menu = new ContextMenu(edit, del);

            edit.setOnAction(e -> { Room s = row.getItem(); if (s != null) handleEditRoom(s); });
            del.setOnAction(e -> { Room s = row.getItem(); if (s != null) handleDeleteRoom(s); });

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
        colCode.setCellValueFactory(d ->
            new ReadOnlyStringWrapper(d.getValue().code())
        );

        colName.setCellValueFactory(d ->
            new ReadOnlyStringWrapper(d.getValue().name())
        );

        colCapacity.setCellValueFactory(d ->
            new ReadOnlyObjectWrapper<>(d.getValue().capacity())
        );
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
    
 // ---------- Data ----------
    private void reloadPage() {
        try {
            totalRooms = roomService.countRooms(currentQuery);

            int totalPages = Math.max(1, (int) Math.ceil((double) totalRooms / pageSize));
            if (currentPage > totalPages) currentPage = totalPages;
            if (currentPage < 1) currentPage = 1;

            var rows = roomService.getRoomsPage(currentPage, pageSize, currentQuery, orderBy, ascending);
            backing.setAll(rows);

            pager.update(totalRooms);
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not load rooms page.");
            ex.printStackTrace();
        }
    }

    private void onResetRequested() {
        // Clear the visual search field
        toolbarHandle.clearSearch();
        
        // JavaFX: clear header sort (this will trigger applySortFromHeaderAndReload)
        roomsTable.getSortOrder().clear();
        
        // Clear server query
        currentQuery = "";
        
        // Re-apply server defaults (robust if header ends up NONE)
        orderBy   = "room_name";
        ascending = true;
        reloadPage(); // keep current page
    }

    private void onAddRequested() {
        var result = Dialogs.addRoomDialog();
        if (result.isEmpty()) return;

        var s = result.get();
        try {
    			var created = roomService.createRoom(s.code(), s.name(), s.capacity());
            if (created != null) {
                reloadPage();
            } else {
                Dialogs.info("Create failed", "The room could not be created.");
            }
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not create room.");
            ex.printStackTrace();
        }
    }

    // ---------- Sorting ----------
    private void applySortFromHeaderAndReload() {
        var mapped = SortMapper.map(
            roomsTable,
            "room_name",
            true,
            Map.of(
                "Room Code", "room_code",
                "Room Name", "room_name",
                "Capacity",  "seating_capacity"
            )
        );
        orderBy   = mapped.getKey();
        ascending = mapped.getValue();
        reloadPage();
    }

    // ---------- CRUD ----------
    private void handleEditRoom(Room s) {
        var result = Dialogs.editRoomDialog(s);
        if (result.isEmpty()) return;

        var updated = result.get();
        try {
            boolean ok = roomService.updateRoom(updated);
            if (ok) {
                // Reload the current page so we pick up normalized names
                reloadPage();
            } else {
                Dialogs.info("Update failed", "The room could not be updated.");
            }
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not update room.");
            ex.printStackTrace();
        }
    }

    private void handleDeleteRoom(Room s) {
        if (!Dialogs.confirm("Delete room", "Delete room " + s.name() + "?")) return;

        try {
            boolean ok = roomService.deleteRoom(s.id());
            if (ok) reloadPage();
            else Dialogs.info("Delete failed", "The room could not be deleted.");
        } catch (Exception ex) {
            Dialogs.error("Error", "Could not delete room.");
            ex.printStackTrace();
        }
    }
}
