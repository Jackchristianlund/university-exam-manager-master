package dao.impl;

import dao.ExamDao;
import db.Db;
import model.Exam;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of ExamDao.
 * Executes SQL queries against the exam table.
 *
 * @author Jack Christian Lund 
 */
public class ExamDaoJdbc implements ExamDao {

    @Override
    public List<Exam> findAll() {
        List<Exam> exams = new ArrayList<>();
        String sql = "SELECT id, course_id, room_id, exam_date FROM exam";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    exams.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return exams;
    }

    @Override
    public Exam findById(int id) {
        String sql = "SELECT id, course_id, room_id, exam_date FROM exam WHERE id = ?";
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
    public int countAll() {
        String sql = "SELECT COUNT(*) FROM exam";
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
    public int insert(Exam exam) {
        String sql = "INSERT INTO exam (course_id, room_id, exam_date) VALUES (?, ?, ?)";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, exam.courseId());
            ps.setInt(2, exam.roomId());
            ps.setDate(3, Date.valueOf(exam.examDate()));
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
    public boolean update(Exam exam) {
        String sql = "UPDATE exam SET course_id = ?, room_id = ?, exam_date = ? WHERE id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, exam.courseId());
            ps.setInt(2, exam.roomId());
            ps.setDate(3, Date.valueOf(exam.examDate()));
            ps.setInt(4, exam.id());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public boolean deleteById(int id) {
        String sql = "DELETE FROM exam WHERE id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public List<Exam> findByCourseSignupId(int courseSignupId) {
        // Method retained for interface compatibility but no longer used
        // now that Exam is course-based rather than signup-based.
        return new ArrayList<>();
    }

    private Exam mapRow(ResultSet rs) throws SQLException {
        return new Exam(
                rs.getInt("id"),
                rs.getInt("course_id"),
                rs.getInt("room_id"),
                rs.getDate("exam_date").toLocalDate()
        );
    }
}

