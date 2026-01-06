package util;

import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.util.AbstractMap;
import java.util.Map;

/**
 * SortMapper — maps JavaFX TableView header sort state to SQL ORDER BY rules.
 *
 * Responsibilities
 * • Read JavaFX's 3-state sorting (ASC / DESC / NONE).
 * • Convert the active column header → SQL column name + direction.
 * • Provide fallback to default column and direction when no sort active.
 *
 * Why it exists
 * • Keeps controllers lightweight.
 * • Reusable across Students / Teachers / Courses tables.
 * • No DB logic — only maps UI state to strings/booleans.
 *
 * Usage (controller):
 *
 *     var result = SortMapper.map(
 *         studentsTable,
 *         "first_name",  // default column
 *         true,          // default asc
 *         Map.of(
 *            "First Name", "first_name",
 *            "Last Name",  "last_name",
 *            "Email",      "email"
 *         )
 *     );
 *
 *     orderBy   = result.getKey();
 *     ascending = result.getValue();
 *
 * Notes
 * • Keys in `headerToColumn` should match visible column headers (`col.getText()`).
 * • Unknown labels fall back to the default.
 *
 * @author Sondre Hall Jenssen
 */
public final class SortMapper {

    /**
     * @param table           TableView the controller is managing
     * @param defaultColumn   SQL column to fall back to
     * @param defaultAsc      true = ASC default, false = DESC default
     * @param headerToColumn  mapping of UI header → SQL column name
     *
     * @return                Map.Entry(orderBy, ascending)
     */
    public static Map.Entry<String, Boolean> map(
            TableView<?> table,
            String defaultColumn,
            boolean defaultAsc,
            Map<String, String> headerToColumn
    ) {
        if (table == null || table.getSortOrder() == null || table.getSortOrder().isEmpty()) {
            return entry(defaultColumn, defaultAsc);
        }

        TableColumn<?, ?> c = table.getSortOrder().get(0);
        String header = (c == null || c.getText() == null)
                ? defaultColumn
                : c.getText().trim();

        String sqlColumn = headerToColumn.getOrDefault(header, defaultColumn);

        boolean asc = (c.getSortType() == null) ||
                      (c.getSortType() == TableColumn.SortType.ASCENDING);

        return entry(sqlColumn, asc);
    }

    // small helper to avoid verbose Map.Entry creation in Java
    private static Map.Entry<String, Boolean> entry(String col, boolean asc) {
        return new AbstractMap.SimpleEntry<>(col, asc);
    }

    private SortMapper() {}
}
