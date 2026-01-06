// Defines DAO interface for Room database access.
// Methods for CRUD and queries will be added later.
// Defines DAO interface for Room database access.
// Methods for CRUD and queries will be added later.
package dao;

import model.Room;
import java.util.List;

/**
 * Data access interface for students.
 *
 * Responsibilities:
 * - Provides read and write operations for the room table.
 * - Exposes paging, search, and server-side sorting for large datasets.
 *
 * Authorization:
 * - Not handled here. Enforced by the service layer.
 *
 * @author Anh Alexander Le
 */
public interface RoomDao {

    /** Returns all rooms ordered by first and last name of room. (Small datasets / debugging) */
    List<Room> findAll();

    /** Finds a single room by id or returns null if not found. */
    Room findById(int id);

    /** Returns total number of room rows (no filter). */
    int countAll();

    /** Returns total number of room rows that match a free-text query. */
    int countByQuery(String query);

    /**
     * Returns a page ordered by the provided server-side sort.
     *
     * @param limit   number of rows to return (page size)
     * @param offset  number of rows to skip ( (page-1) * pageSize )
     * @param orderBy server column key ("first_name", "last_name", "email")
     * @param asc     true for ascending, false for descending
     */
    List<Room> findPage(int limit, int offset, String orderBy, boolean asc);

    /**
     * Returns a filtered page ordered by the provided server-side sort.
     *
     * @param query   free-text query for first_name, last_name, or email
     * @param limit   number of rows to return
     * @param offset  number of rows to skip
     * @param orderBy server column key ("first_name", "last_name", "email")
     * @param asc     true for ascending, false for descending
     */
    List<Room> findPageByQuery(String query, int limit, int offset, String orderBy, boolean asc);

    /** Updates an existing room row by id. Returns true on one-row update. */
    boolean update(Room s);

    /** Deletes a room by id. Returns true on one-row delete. */
    boolean deleteById(int id);

    /**
     * Inserts a new room and returns the generated id (or -1 on failure).
     * Expected to set: name.
     */
    int insert(Room s);
}
