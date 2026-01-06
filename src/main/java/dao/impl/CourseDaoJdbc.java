package dao.impl;

import dao.CourseDao;
import db.Db;
import model.Course;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 
 *
 * @author Viktor Eliassen
 */

public class CourseDaoJdbc implements CourseDao {

	
    private static final String SQL_FIND_ALL = """
        SELECT id, credits, teacher_id, course_code, title, semester, semester_year
        FROM course
        ORDER BY course_code, title
        """;

    private static final String SQL_COUNT_ALL = """
        SELECT COUNT(*) AS c FROM course
        """;

    private static final String SQL_COUNT_BY_QUERY = """
        SELECT COUNT(*) AS c
        FROM course
        WHERE course_code LIKE ?
           OR title LIKE ?
           OR CAST(semester_year AS CHAR) LIKE ?
        """;

    private static final String SQL_FIND_PAGE_BASE = """
        SELECT id, credits, teacher_id, course_code, title, semester, semester_year
        FROM course
        """;

    private static final String SQL_FIND_PAGE_BY_QUERY_BASE = """
        SELECT id, credits, teacher_id, course_code, title, semester, semester_year
        FROM course
        WHERE course_code LIKE ?
           OR title LIKE ?
           OR CAST(semester_year AS CHAR) LIKE ?
        """;

    private static final String SQL_UPDATE = """
        UPDATE course
        SET credits = ?, teacher_id = ?, course_code = ?, title = ?, semester = ?, semester_year = ?
        WHERE id = ?
        """;

    private static final String SQL_DELETE = """
        DELETE FROM course WHERE id = ?
        """;

    private static final String SQL_UPDATE_TEACHER_ID = """
        UPDATE course
        SET teacher_id = ?
        WHERE id = ?
        """;

    private static final String SQL_INSERT = """
        INSERT INTO course (credits, teacher_id, course_code, title, semester, semester_year)
        VALUES (?, ?, ?, ?, ?, ?)
        """;

    //return list of all courses
    @Override
        public List<Course> findAll() {
        List<Course> list = new ArrayList<>();
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_FIND_ALL);
             ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    list.add(new Course(
                        rs.getInt("id"),
                        rs.getInt("credits"),
                        rs.getInt("teacher_id"),
                        rs.getString("course_code"),
                        rs.getString("title"),
                        rs.getString("semester"),
                        rs.getInt("semester_year")
                    ));
                }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }
    
    @Override
    public Course findById(int id) {
        String sql = "SELECT id, credits, teacher_id, course_code, title, semester, semester_year FROM course WHERE id = ?";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Course(
                        rs.getInt("id"),
                        rs.getInt("credits"),
                        rs.getInt("teacher_id"),
                        rs.getString("course_code"),
                        rs.getString("title"),
                        rs.getString("semester"),
                        rs.getInt("semester_year")
                    );
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    @Override
    public List<Course> findByTeacherId(int teacherId) {
        List<Course> list = new ArrayList<>();
        String sql = "SELECT id, credits, teacher_id, course_code, title, semester, semester_year FROM course WHERE teacher_id = ? ORDER BY course_code";
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Course(
                        rs.getInt("id"),
                        rs.getInt("credits"),
                        rs.getInt("teacher_id"),
                        rs.getString("course_code"),
                        rs.getString("title"),
                        rs.getString("semester"),
                        rs.getInt("semester_year")
                    ));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }
    //count all courses
    @Override
    public int countAll() {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_COUNT_ALL);
             ResultSet rs = ps.executeQuery()) {

            return rs.next() ? rs.getInt("c") : 0;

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
            ResultSet rs = ps.executeQuery();

            return rs.next() ? rs.getInt("c") : 0;

        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    @Override
        public List<Course> findPage(int limit, int offset, String orderBy, boolean asc) {
        List<Course> list = new ArrayList<>();
        String sql = SQL_FIND_PAGE_BASE + buildOrderClause(orderBy, asc) + " LIMIT ? OFFSET ?";

        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, Math.max(0, limit));
            ps.setInt(2, Math.max(0, offset));
            ResultSet rs = ps.executeQuery();

                while (rs.next()) {
                    list.add(new Course(
                        rs.getInt("id"),
                        rs.getInt("credits"),
                        rs.getInt("teacher_id"),
                        rs.getString("course_code"),
                        rs.getString("title"),
                        rs.getString("semester"),
                        rs.getInt("semester_year")
                    ));
                }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
        public List<Course> findPageByQuery(String query, int limit, int offset, String orderBy, boolean asc) {
        List<Course> list = new ArrayList<>();
        String sql = SQL_FIND_PAGE_BY_QUERY_BASE + buildOrderClause(orderBy, asc) + " LIMIT ? OFFSET ?";
        String q = likeWrap(query);

        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, q);
            ps.setString(2, q);
            ps.setString(3, q);
            ps.setInt(4, Math.max(0, limit));
            ps.setInt(5, Math.max(0, offset));

            ResultSet rs = ps.executeQuery();

                while (rs.next()) {
                    list.add(new Course(
                        rs.getInt("id"),
                        rs.getInt("credits"),
                        rs.getInt("teacher_id"),
                        rs.getString("course_code"),
                        rs.getString("title"),
                        rs.getString("semester"),
                        rs.getInt("semester_year")
                    ));
                }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
    public boolean update(Course c) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_UPDATE)) {

            ps.setInt(1, c.credits());
			if (c.teacherId() <= 0) {
				ps.setNull(2, Types.INTEGER);
			} else {
				ps.setInt(2, c.teacherId());
			}
            ps.setString(3, c.courseCode());
            ps.setString(4, c.courseTitle());
            ps.setString(5, c.semester());
            ps.setInt(6, c.semesterYear());
            ps.setInt(7, c.id());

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
    public int insert(Course c) {
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, c.credits());
			if (c.teacherId() <= 0) {
				ps.setNull(2, Types.INTEGER);
			} else {
				ps.setInt(2, c.teacherId());
			}
            ps.setString(3, c.courseCode());
            ps.setString(4, c.courseTitle());
            ps.setString(5, c.semester());
            ps.setInt(6, c.semesterYear());

            int affected = ps.executeUpdate();
            if (affected == 1) {
                ResultSet keys = ps.getGeneratedKeys();
                if (keys.next()) return keys.getInt(1);
            }
            return -1;

        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    @Override
    public boolean updateAccountId(int courseId, int teacherId) {
        // For course: updateTeacherId makes more sense
        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(SQL_UPDATE_TEACHER_ID)) {

            ps.setInt(1, teacherId);
            ps.setInt(2, courseId);

            return ps.executeUpdate() == 1;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    //helpers
    private static String likeWrap(String q) {
        if (q == null || q.isBlank()) return "%";
        return "%" + q.trim() + "%";
    }

    private static String buildOrderClause(String orderBy, boolean asc) {
        String dir = asc ? "ASC" : "DESC";

        String col;
        if ("course_code".equalsIgnoreCase(orderBy)) col = "course_code";
        else if ("title".equalsIgnoreCase(orderBy)) col = "title";
        else col = "course_code"; // default

        return " ORDER BY " + col + " " + dir + ", title ASC";
    }
}
