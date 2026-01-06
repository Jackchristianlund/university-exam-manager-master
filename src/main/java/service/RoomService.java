// Service layer for Room-related business logic.
// Sits between UI controllers and RoomDao.
// Service layer for Room-related business logic.
// Sits between UI controllers and RoomDao.

/**
* RoomService – business logic layer for rooms.
*Responsibilities:
* - Normalizes and validates room fields
* - Provides paginated and searchable read operations
* - Delegates all database operations to RoomDao
* - Mirrors the behavior of CourseService for consistency
* @author Anh Alexander Le 
*/
package service;

import java.util.List;
import java.util.Objects;
import util.Log;

import dao.RoomDao;
import dao.impl.RoomDaoJdbc;
import model.Room;

/**
 * RoomService — Business logic for managing rooms.
 *
 * Responsibilities:
 * - Normalizes and validates room fields
 * - Provides paginated and searchable read operations
 * - Delegates all database operations to RoomDao
 *
 * @author Anh Alexander Le
 */
public class RoomService {
    private final RoomDao roomDao;

    /** Default constructor uses JDBC implementations. */
    public RoomService() {
        this(new RoomDaoJdbc());
    }


	/** DI-friendly constructor. */
    public RoomService(RoomDao roomDao) {
        this.roomDao = Objects.requireNonNull(roomDao, "roomDao");
    }
	
    // ---------------------------------------------------------------------
    // Rooms – READ
    // ---------------------------------------------------------------------

    public int countRooms(String query) throws Exception {
        String q = normalizeQuery(query);
        if (q.isEmpty()) {
            return roomDao.countAll();
        } else {
            return roomDao.countByQuery(q);
        }
    }


    /**
     * Returns a 1-based page of rooms, optionally filtered by query.
     * Uses DAO signatures: findPage(limit, offset, orderBy, asc) and
     * findPageByQuery(query, limit, offset, orderBy, asc).
     */
    public List<Room> getRoomsPage(int page,
                                         int pageSize,
                                         String query,
                                         String orderBy,
                                         boolean ascending) throws Exception {
        int safePage     = Math.max(1, page);
        int safePageSize = Math.max(1, pageSize);
        int offset       = (safePage - 1) * safePageSize;

        String q  = normalizeQuery(query);
        String ob = sanitizeOrderBy(orderBy);
        boolean asc = ascending;

        if (q.isEmpty()) {
            return roomDao.findPage(safePageSize, offset, ob, asc);
        } else {
            return roomDao.findPageByQuery(q, safePageSize, offset, ob, asc);
        }
    }
    
    
    
    // ---------------------------------------------------------------------
    // Rooms – CREATE
    // ---------------------------------------------------------------------
    
    /**
     * Creates a room row. Returns the created Room with generated id, or null on failure.
     */

    public Room createRoom(String code, String name, Integer capacity) throws Exception {
        String normalizedCode = normalizeCode(code);
        String normalizedName = normalizeName(name);

        if (!isValidCode(normalizedCode) || !isValidName(normalizedName)) {
            return null;
        }

        Room toInsert = new Room(0, normalizedCode, normalizedName, capacity);
        int newId = roomDao.insert(toInsert);
        if (newId > 0) {
            Log.audit("(system)", "ROOM", "CREATE", "Created room: " + normalizedCode + " - " + normalizedName + " (ID: " + newId + ")");
            return new Room(newId, normalizedCode, normalizedName, capacity);
        }
        return null;
    }
    
 // ---------------------------------------------------------------------
    // Rooms – UPDATE
    // ---------------------------------------------------------------------

    /**
     * Updates an existing room. Returns true if the row is OK after this call.
     * We treat "no-op" as success because MySQL returns 0 affected rows when
     * new values equal existing values.
     */
    public boolean updateRoom(Room updated) throws Exception {
        if (updated == null || updated.id() <= 0) return false;

        String normalizedCode = normalizeCode(updated.code());
        String normalizedName = normalizeName(updated.name());
        Integer c = updated.capacity();

        if (!isValidCode(normalizedCode) || !isValidName(normalizedName)) {
            return false;
        }

        // Attempt UPDATE via DAO. Even if the database reports "no rows changed"
        // because values are identical, we still treat this as success.
        roomDao.update(new Room(updated.id(), normalizedCode, normalizedName, c));
        Log.audit("(system)", "ROOM", "UPDATE", "Updated room ID: " + updated.id() + " (" + normalizedCode + ")");
        return true;
    }
    
    // ---------------------------------------------------------------------
    // Rooms – DELETE
    // ---------------------------------------------------------------------

    public boolean deleteRoom(int id) throws Exception {
        if (id <= 0) return false;
        boolean deleted = roomDao.deleteById(id);
        if (deleted) {
            Log.audit("(system)", "ROOM", "DELETE", "Deleted room ID: " + id);
        }
        return deleted;
    }

    /**
     * Finds a single room by id or returns null when not found.
     */
    public Room findById(int id) {
        if (id <= 0) {
            return null;
        }
        return roomDao.findById(id);
    }

    /**
     * Returns all rooms without filtering. Used for simple dropdowns
     * where we do not need paging or search.
     */
    public List<Room> findAll() {
        return roomDao.findAll();
    }
    
    // ---------------------------------------------------------------------
    // Helpers – validation & normalization
    // ---------------------------------------------------------------------

    private static String normalizeName(String string) {
        if (string == null) return "";
        String trimmed = string.trim();
        // Forbid digits in names
        if (!trimmed.matches("[A-Za-z\\s-]+")) {
            return "";
        }
        if (trimmed.isEmpty()) return "";
        // Ensure first character is uppercase, rest as-is for now
        return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
    }


    private static String normalizeCode(String code) {
        if (code == null) return "";
        return code.trim().toUpperCase();
    }


    private static String normalizeQuery(String s) {
        return (s == null || s.isBlank()) ? "" : s.trim();
    }

    private static boolean isValidName(String s) {
        return s != null && !s.isBlank();
    }

    private static boolean isValidCode(String s) {
        return s != null && !s.isBlank();
    }


    /** Whitelist columns to avoid SQL-injection-by-column-name. */
    private static String sanitizeOrderBy(String orderBy) {
        if (orderBy == null) return "room_name";
        switch (orderBy) {
            case "room_name":
            case "seating_capacity":
                return orderBy;
            default:
                return "room_name";
        }
    }
    
}
