package ui.components;

import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Reusable toolbar for table screens.
 *
 * Responsibilities:
 * • Display Search field, Reset Sorting, Refresh, and optional Add button
 * • Emit search text changes to the controller (controller owns debounce + logic)
 * • Emit reset/refresh/add button actions to controller callbacks
 *
 * Design:
 * • Returns a {@link TableToolbarHandle} so controllers can clear the search field visually
 *   (e.g., on “Reset Sorting”) without this class owning controller logic.
 *
 * Not in scope:
 * • No database logic; does not touch the TableView or paging.
 *
 * @author Sondre Hall Jenssen
 */
public final class TableToolbar {

    /**
     * Build a toolbar with Search, Reset Sorting, Refresh, and optional Add button.
     *
     * @param onSearchChanged called with each search text change (controller handles debounce and server calls)
     * @param onReset         called when Reset Sorting is clicked
     * @param onRefresh       called when Refresh is clicked
     * @param addLabel        optional text for Add button (null/blank = no Add button)
     * @param onAdd           callback when Add button is clicked (ignored if addLabel empty)
     * @return                handle exposing the toolbar node and search field helpers
     */
    public static TableToolbarHandle create(
            Consumer<String> onSearchChanged,
            Runnable onReset,
            Runnable onRefresh,
            String addLabel,
            Runnable onAdd
    ) {
        Objects.requireNonNull(onSearchChanged, "onSearchChanged is required");
        Objects.requireNonNull(onReset, "onReset is required");
        Objects.requireNonNull(onRefresh, "onRefresh is required");

        // Search field
        TextField search = new TextField();
        search.setPromptText("Search…");
        search.textProperty().addListener((obs, oldV, newV) -> {
            String query = (newV == null) ? "" : newV.trim();
            onSearchChanged.accept(query);
        });

        // Buttons
        Button btnReset = new Button("Reset Sorting");
        btnReset.setOnAction(e -> onReset.run());

        Button btnRefresh = new Button("Refresh");
        btnRefresh.setOnAction(e -> onRefresh.run());

        HBox bar;
        if (addLabel != null && !addLabel.isBlank() && onAdd != null) {
            Button btnAdd = new Button(addLabel);
            btnAdd.setOnAction(e -> onAdd.run());
            bar = new HBox(10, search, btnReset, btnRefresh, btnAdd);
        } else {
            bar = new HBox(10, search, btnReset, btnRefresh);
        }

        return new TableToolbarHandle(bar, search);
    }

    private TableToolbar() {}
}
