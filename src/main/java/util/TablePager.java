package util;

import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.util.Objects;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * TablePager — tiny helper to manage 1-based paging controls (Prev / Next / PageInfo).
 *
 * Responsibilities
 * • Own the simple math for total pages and button enabled/disabled states.
 * • Keep the page display label in sync: "Page X of Y (N total)".
 * • Change the current page via provided getters/setters; never talks to services/DB.
 *
 * How to use (controller):
 * 1) Construct once with your Prev/Next buttons, info label, and hooks:
 *      - getPage() / setPage(int) refer to your controller's current page (1-based).
 *      - getTotalItems() returns your latest total count (e.g., from a count query).
 *      - pageSizeSupplier returns the current page size (constant or dynamic).
 * 2) Provide onPageChange (Runnable) if you want the pager to wire button actions
 *    itself. The runnable should trigger your "reloadPage()" logic.
 *    If you prefer manual wiring, pass null and call goPrev()/goNext() from your
 *    own button handlers instead.
 * 3) After each successful reload, call pager.update(totalItems).
 *
 * Notes
 * • This class is UI-only glue; it does not fetch data.
 * • It assumes 1-based pages. It clamps current page into [1..totalPages].
 * • If totalItems == 0, it shows "Page 1 of 1 (0 total)" and disables both buttons.
 *
 * @author Sondre Hall Jenssen
 */
public final class TablePager {

    private final Button prevBtn;
    private final Button nextBtn;
    private final Label infoLabel;

    private final IntSupplier getPage;        // returns current 1-based page
    private final IntConsumer setPage;        // sets current 1-based page
    private final IntSupplier getTotalItems;  // returns latest total item count
    private final IntSupplier pageSizeSupplier; // returns current page size
    private final Runnable onPageChange;      // may be null; called after page changes

    /**
     * Full constructor (auto-wires button actions to change page and call onPageChange).
     */
    public TablePager(Button prevBtn,
                      Button nextBtn,
                      Label infoLabel,
                      IntSupplier getPage,
                      IntConsumer setPage,
                      IntSupplier getTotalItems,
                      IntSupplier pageSizeSupplier,
                      Runnable onPageChange) {

        this.prevBtn = Objects.requireNonNull(prevBtn, "prevBtn is required");
        this.nextBtn = Objects.requireNonNull(nextBtn, "nextBtn is required");
        this.infoLabel = Objects.requireNonNull(infoLabel, "infoLabel is required");
        this.getPage = Objects.requireNonNull(getPage, "getPage is required");
        this.setPage = Objects.requireNonNull(setPage, "setPage is required");
        this.getTotalItems = Objects.requireNonNull(getTotalItems, "getTotalItems is required");
        this.pageSizeSupplier = Objects.requireNonNull(pageSizeSupplier, "pageSizeSupplier is required");
        this.onPageChange = onPageChange; // may be null

        // If a reload callback is provided, wire the buttons now.
        if (this.onPageChange != null) {
            this.prevBtn.setOnAction(e -> {
                if (goPrev()) {
                    System.out.println("DEBUG TablePager: goPrev -> page=" + getPage.getAsInt());
                    this.onPageChange.run();
                }
            });
            this.nextBtn.setOnAction(e -> {
                if (goNext()) {
                    System.out.println("DEBUG TablePager: goNext -> page=" + getPage.getAsInt());
                    this.onPageChange.run();
                }
            });
        }
    }

    /**
     * Lightweight constructor (no automatic button wiring).
     * Controller should call goPrev()/goNext() from its own handlers.
     */
    public TablePager(Button prevBtn,
                      Button nextBtn,
                      Label infoLabel,
                      IntSupplier getPage,
                      IntConsumer setPage,
                      IntSupplier getTotalItems,
                      IntSupplier pageSizeSupplier) {
        this(prevBtn, nextBtn, infoLabel, getPage, setPage, getTotalItems, pageSizeSupplier, null);
    }

    /**
     * Updates the label and button enabled/disabled state.
     * Call this after each successful data reload.
     *
     * @param totalItems the latest total count (usually what you just fetched)
     */
    public void update(int totalItems) {
        int pageSize = Math.max(1, pageSizeSupplier.getAsInt());
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));

        int current = clamp(getPage.getAsInt(), 1, totalPages);
        if (current != getPage.getAsInt()) {
            setPage.accept(current);
        }

        infoLabel.setText("Page " + current + " of " + totalPages + " (" + totalItems + " total)");
        prevBtn.setDisable(current <= 1);
        nextBtn.setDisable(current >= totalPages);
    }

    /**
     * Moves to previous page if possible. Returns true if page actually changed.
     */
    public boolean goPrev() {
        int current = getPage.getAsInt();
        if (current > 1) {
            setPage.accept(current - 1);
            return true;
        }
        return false;
    }

    /**
     * Moves to next page if possible. Returns true if page actually changed.
     */
    public boolean goNext() {
        int pageSize = Math.max(1, pageSizeSupplier.getAsInt());
        int totalItems = Math.max(0, getTotalItems.getAsInt());
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));

        int current = getPage.getAsInt();
        if (current < totalPages) {
            setPage.accept(current + 1);
            return true;
        }
        return false;
    }

    // --- tiny helper ---
    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
