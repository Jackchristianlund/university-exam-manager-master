// JDBC implementation of RoomDao.
// Will contain SQL for reading and writing Room data.
package dao.impl;

import dao.RoomDao;
import db.Db;
import model.Room;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of RoomDao.
 *
 * Responsibilities:
 * - Executes SQL to read, insert, update, and delete rooms rows.
 * - Supports server-side paging, search, and sorting for large tables.
 *
 * Design:
 * - Uses try-with-resources for safe cleanup.
 * - Whitelists ORDER BY columns to avoid SQL injection.
 * - Default ordering is first_name, last_name.
 *
 * @author Anh Alexander le
 */
public class RoomDaoJdbc implements RoomDao {

    // Simple debug endpoints (not used in paging UI)
    private static final String SQL_FIND_ALL = """
        SELECT id, room_code, room_name, seating_capacity
        FROM room
        ORDER BY room_code, room_name
        """;

    private static final String SQL_COUNT_ALL = """
        SELECT COUNT(*) AS c FROM room
        """;

    private static final String SQL_COUNT_BY_QUERY = """
        SELECT COUNT(*) AS c
        FROM room
        WHERE room_code LIKE ?
           OR room_name LIKE ?
        """;

    // Paging + sorting (default order injected by buildOrderClause)SQL_FIND_PAGE_BY_QUERY_BASE 
    private static final String SQL_FIND_PAGE_BASE = """
        SELECT id, room_code, room_name, seating_capacity
        FROM room
        """;

    private static final String SQL_FIND_PAGE_BY_QUERY_BASE = """
        SELECT id, room_code, room_name, seating_capacity
        FROM room
        WHERE room_code LIKE ?
           OR room_name LIKE ?
        """;

    private static final String SQL_UPDATE = """
        UPDATE room
        SET room_code = ?, room_name = ?, seating_capacity = ?
        WHERE id = ?
        """;

    private static final String SQL_DELETE = """
        DELETE FROM room
        WHERE id = ?
        """;

    // enrollment_date has a DB default; omission is safe.

    private static final String SQL_INSERT =
    """
        INSERT INTO room (room_code, room_name, seating_capacity)
        VALUES (?, ?, ?)
    """;

    @Override
        public List<Room> findAll() {
        List<Room> list = new ArrayList<>();
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    String code = rs.getString("room_code");
                    String name = rs.getString("room_name");
                    int capacity = rs.getInt("seating_capacity");
                    list.add(new Room(id, code, name, capacity));
                }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
    public Room findById(int id) {
        String sql = "SELECT id, room_code, room_name, seating_capacity FROM room WHERE id = ?";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int roomId = rs.getInt("id");
                    String code = rs.getString("room_code");
                    String name = rs.getString("room_name");
                    int capacity = rs.getInt("seating_capacity");
                    return new Room(roomId, code, name, capacity);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public int countAll() {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_COUNT_ALL);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt("c");
            return 0;
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    @Override
    public int countByQuery(String query) {
        String q = likeWrap(query);
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_COUNT_BY_QUERY)) {
            ps.setString(1, q);
            ps.setString(2, q);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("c");
                return 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    @Override
        public List<Room> findPage(int limit, int offset, String orderBy, boolean asc) {
        List<Room> list = new ArrayList<>();
        String sql = SQL_FIND_PAGE_BASE + buildOrderClause(orderBy, asc) + " LIMIT ? OFFSET ?";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, Math.max(0, limit));
            ps.setInt(2, Math.max(0, offset));

            try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int id = rs.getInt("id");
                        String code = rs.getString("room_code");
                        String name = rs.getString("room_name");
                        int capacity = rs.getInt("seating_capacity");
                        list.add(new Room(id, code, name, capacity));
                    }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
	public List<Room> findPageByQuery(String query, int limit, int offset, String orderBy, boolean asc) {
        List<Room> list = new ArrayList<>();
        String sql = SQL_FIND_PAGE_BY_QUERY_BASE + buildOrderClause(orderBy, asc) + " LIMIT ? OFFSET ?";
        String q = likeWrap(query);

        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, q);          // room_code LIKE ?
            ps.setString(2, q);          // room_name LIKE ?
            ps.setInt(3, limit);         // LIMIT ?
            ps.setInt(4, offset);        // OFFSET ?

            try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int id = rs.getInt("id");
                        String code = rs.getString("room_code");
                        String name = rs.getString("room_name");
                        int capacity = rs.getInt("seating_capacity");
                        list.add(new Room(id, code, name, capacity));
                    }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }


    @Override
        public boolean update(Room s) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_UPDATE)) {
                ps.setString(1, s.code());
                ps.setString(2, s.name());
                ps.setInt(3, s.capacity());
                ps.setInt(4, s.id());
            return ps.executeUpdate() == 1;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    public boolean deleteById(int id) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() == 1;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
        public int insert(Room s) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, s.code());
                ps.setString(2, s.name());
                ps.setInt(3, s.capacity());
            int affected = ps.executeUpdate();
            if (affected == 1) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) return keys.getInt(1);
                }
            }
            return -1;
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    // ---------- Small SQL helpers ----------

    /** LIKE wrapper: null/blank -> "%" to match all (used for query=empty). */
    private static String likeWrap(String q) {
        if (q == null || q.isBlank()) return "%";
        return "%" + q.trim() + "%";
    }

    /**
     * Builds a safe ORDER BY clause using a whitelist of columns.
     * Default: ORDER BY first_name, last_name (ascending/descending applied to first column).
     */
    private static String buildOrderClause(String orderBy, boolean asc) {
        String dir = asc ? "ASC" : "DESC";

        // Whitelist known columns
        String col;
        if ("room_code".equalsIgnoreCase(orderBy)) col = "room_code";
        else if ("room_name".equalsIgnoreCase(orderBy)) col = "room_name";
        else if ("seating_capacity".equalsIgnoreCase(orderBy)) col = "seating_capacity";
        else col = "room_name"; // default

        // Stable secondary key for consistent tie-breaking
        if ("room_code".equals(col)) {
            return " ORDER BY room_code " + dir + ", room_name ASC";
        } else if ("room_name".equals(col)) {
            return " ORDER BY room_name " + dir + ", seating_capacity ASC";
        } else { // seating_capacity
            return " ORDER BY seating_capacity " + dir + ", room_name ASC";
        }
    }
}
