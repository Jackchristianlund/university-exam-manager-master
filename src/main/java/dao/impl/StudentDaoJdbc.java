package dao.impl;

import dao.StudentDao;
import db.Db;
import model.Student;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of StudentDao.
 *
 * Responsibilities:
 * - Executes SQL to read, insert, update, and delete student rows.
 * - Supports server-side paging, search, and sorting for large tables.
 *
 * Design:
 * - Uses try-with-resources for safe cleanup.
 * - Whitelists ORDER BY columns to avoid SQL injection.
 * - Default ordering is first_name, last_name.
 *
 * @author Sondre Hall Jenssen
 */
public class StudentDaoJdbc implements StudentDao {

    // Simple debug endpoints (not used in paging UI)
    private static final String SQL_FIND_ALL = """
        SELECT id, account_id, first_name, last_name, email
        FROM student
        ORDER BY first_name, last_name
        """;

    private static final String SQL_COUNT_ALL = """
        SELECT COUNT(*) AS c FROM student
        """;

    private static final String SQL_COUNT_BY_QUERY = """
        SELECT COUNT(*) AS c
        FROM student
        WHERE first_name LIKE ? OR last_name LIKE ? OR email LIKE ?
        """;

    // Paging + sorting (default order injected by buildOrderClause)
    private static final String SQL_FIND_PAGE_BASE = """
        SELECT s.id, s.account_id, s.first_name, s.last_name, s.email
        FROM student s
        LEFT JOIN account a ON a.id = s.account_id
        """;

    private static final String SQL_FIND_PAGE_BY_QUERY_BASE = """
        SELECT s.id, s.account_id, s.first_name, s.last_name, s.email
        FROM student s
        LEFT JOIN account a ON a.id = s.account_id
        WHERE s.first_name LIKE ? OR s.last_name LIKE ? OR s.email LIKE ?
        """;

    private static final String SQL_UPDATE = """
        UPDATE student
        SET first_name = ?, last_name = ?, email = ?
        WHERE id = ?
        """;

    private static final String SQL_DELETE = """
        DELETE FROM student
        WHERE id = ?
        """;

    private static final String SQL_UPDATE_ACCOUNT_ID = """
        UPDATE student
        SET account_id = ?
        WHERE id = ?
        """;

    // enrollment_date has a DB default; omission is safe.
    private static final String SQL_INSERT = """
        INSERT INTO student (account_id, first_name, last_name, email)
        VALUES (?, ?, ?, ?)
        """;

    @Override
    public List<Student> findAll() {
        List<Student> list = new ArrayList<>();
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("id");
                int accountId = rs.getInt("account_id");
                String first = rs.getString("first_name");
                String last = rs.getString("last_name");
                String email = rs.getString("email");
                list.add(new Student(id, accountId, first, last, email));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }
    
    @Override
    public Student findById(int id) {
        String sql = "SELECT id, account_id, first_name, last_name, email FROM student WHERE id = ?";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Student(
                        rs.getInt("id"),
                        rs.getInt("account_id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("email")
                    );
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    @Override
    public Student findByAccountId(int accountId) {
        String sql = "SELECT id, account_id, first_name, last_name, email FROM student WHERE account_id = ?";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Student(
                        rs.getInt("id"),
                        rs.getInt("account_id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("email")
                    );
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
            ps.setString(3, q);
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
    public List<Student> findPage(int limit, int offset, String orderBy, boolean asc) {
        List<Student> list = new ArrayList<>();
        String sql = SQL_FIND_PAGE_BASE + buildOrderClause(orderBy, asc) + " LIMIT ? OFFSET ?";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, Math.max(0, limit));
            ps.setInt(2, Math.max(0, offset));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    int accountId = rs.getInt("account_id");
                    String first = rs.getString("first_name");
                    String last = rs.getString("last_name");
                    String email = rs.getString("email");
                    list.add(new Student(id, accountId, first, last, email));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
    public List<Student> findPageByQuery(String query, int limit, int offset, String orderBy, boolean asc) {
        List<Student> list = new ArrayList<>();
        String sql = SQL_FIND_PAGE_BY_QUERY_BASE + buildOrderClause(orderBy, asc) + " LIMIT ? OFFSET ?";
        String q = likeWrap(query);

        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {

            // WHERE params
            ps.setString(1, q);
            ps.setString(2, q);
            ps.setString(3, q);

            // LIMIT/OFFSET
            ps.setInt(4, Math.max(0, limit));
            ps.setInt(5, Math.max(0, offset));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    int accountId = rs.getInt("account_id");
                    String first = rs.getString("first_name");
                    String last = rs.getString("last_name");
                    String email = rs.getString("email");
                    list.add(new Student(id, accountId, first, last, email));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
    public boolean update(Student s) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, s.firstName());
            ps.setString(2, s.lastName());
            ps.setString(3, s.email());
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
    public int insert(Student s) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, s.accountId());
            ps.setString(2, s.firstName());
            ps.setString(3, s.lastName());
            ps.setString(4, s.email());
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

    @Override
    public boolean updateAccountId(int studentId, int accountId) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_UPDATE_ACCOUNT_ID)) {
            ps.setInt(1, accountId);
            ps.setInt(2, studentId);
            return ps.executeUpdate() == 1;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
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
        if ("username".equalsIgnoreCase(orderBy)) col = "username";
        else if ("last_name".equalsIgnoreCase(orderBy)) col = "last_name";
        else if ("email".equalsIgnoreCase(orderBy)) col = "email";
        else col = "first_name"; // default

        // Use joined account.username when requested; otherwise fall back
        // to stable name/email ordering. Prefix columns with table aliases.
        if ("username".equals(col)) {
            return " ORDER BY a.username " + dir + ", s.first_name ASC, s.last_name ASC";
        } else if ("first_name".equals(col)) {
            return " ORDER BY s.first_name " + dir + ", s.last_name ASC";
        } else if ("last_name".equals(col)) {
            return " ORDER BY s.last_name " + dir + ", s.first_name ASC";
        } else { // email
            return " ORDER BY s.email " + dir + ", s.first_name ASC, s.last_name ASC";
        }
    }
}
