package dao.impl;

import dao.CourseSignupDao;
import db.Db;
import model.CourseSignup;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of CourseSignupDao.
 * Manages student course enrollments in the database.
 *
 * @author Kinga Dorota Dinter
 */
public class CourseSignupDaoJdbc implements CourseSignupDao {

    @Override
    public List<CourseSignup> findAll() {
        List<CourseSignup> signups = new ArrayList<>();
        String sql = "SELECT id, student_id, course_id, enrollment_date FROM student_course_enrollment ORDER BY enrollment_date DESC";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    signups.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return signups;
    }

    @Override
    public CourseSignup findById(int id) {
        String sql = "SELECT id, student_id, course_id, enrollment_date FROM student_course_enrollment WHERE id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public List<CourseSignup> findByStudentId(int studentId) {
        List<CourseSignup> signups = new ArrayList<>();
        String sql = "SELECT id, student_id, course_id, enrollment_date FROM student_course_enrollment WHERE student_id = ? ORDER BY enrollment_date DESC";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    signups.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return signups;
    }

    @Override
    public List<CourseSignup> findByCourseId(int courseId) {
        List<CourseSignup> signups = new ArrayList<>();
        String sql = "SELECT id, student_id, course_id, enrollment_date FROM student_course_enrollment WHERE course_id = ? ORDER BY enrollment_date DESC";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    signups.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return signups;
    }

    @Override
    public CourseSignup findByStudentAndCourse(int studentId, int courseId) {
        String sql = "SELECT id, student_id, course_id, enrollment_date FROM student_course_enrollment WHERE student_id = ? AND course_id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public int insert(CourseSignup signup) {
        String sql = "INSERT INTO student_course_enrollment (student_id, course_id, enrollment_date) VALUES (?, ?, ?)";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, signup.studentId());
            ps.setInt(2, signup.courseId());
            ps.setDate(3, signup.enrollmentDate() != null ? Date.valueOf(signup.enrollmentDate()) : Date.valueOf(LocalDate.now()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1;
    }

    @Override
    public boolean deleteById(int id) {
        String sql = "DELETE FROM student_course_enrollment WHERE id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public int countAll() {
        String sql = "SELECT COUNT(*) FROM student_course_enrollment";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    @Override
    public int countByStudentId(int studentId) {
        String sql = "SELECT COUNT(*) FROM student_course_enrollment WHERE student_id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    @Override
    public int countByCourseId(int courseId) {
        String sql = "SELECT COUNT(*) FROM student_course_enrollment WHERE course_id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    private CourseSignup mapRow(ResultSet rs) throws SQLException {
        Date enrollmentDate = rs.getDate("enrollment_date");
        return new CourseSignup(
            rs.getInt("id"),
            rs.getInt("student_id"),
            rs.getInt("course_id"),
            enrollmentDate != null ? enrollmentDate.toLocalDate() : LocalDate.now()
        );
    }
}

