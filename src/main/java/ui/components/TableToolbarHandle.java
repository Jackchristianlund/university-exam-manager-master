package ui.components;

import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

/**
 * TableToolbarHandle – a small handle object returned by TableToolbar.create(...).
 *
 * Purpose:
 * • Give controllers safe access to the toolbar node (for placement in the UI).
 * • Provide simple methods to read/write/clear the search field text.
 *
 * Notes:
 * • This class has no business logic; it just exposes minimal UI control.
 *
 * @author Sondre Hall Jenssen
 */
public final class TableToolbarHandle {

    private final HBox node;
    private final TextField searchField;

    TableToolbarHandle(HBox node, TextField searchField) {
        this.node = node;
        this.searchField = searchField;
    }

    /** The HBox toolbar node you add to your scene (e.g., toolbarHost.getChildren().setAll(handle.node())). */
    public HBox node() {
        return node;
    }

    /** Programmatically clear the search text (e.g., on “Reset Sorting”). */
    public void clearSearch() {
        searchField.clear();
    }

    /** Set the search text programmatically (optional convenience). */
    public void setSearchText(String text) {
        searchField.setText(text == null ? "" : text);
    }

    /** Read the current search text (trim is left to the caller). */
    public String getSearchText() {
        String s = searchField.getText();
        return s == null ? "" : s;
    }
}
