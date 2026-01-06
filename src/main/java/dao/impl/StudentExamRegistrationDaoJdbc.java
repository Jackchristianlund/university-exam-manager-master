package dao.impl;

import dao.StudentExamRegistrationDao;
import db.Db;
import model.StudentExamRegistration;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of StudentExamRegistrationDao.
 * @author Jack Christian Lund
 */
public class StudentExamRegistrationDaoJdbc implements StudentExamRegistrationDao {

    @Override
    public StudentExamRegistration findById(int id) {
        String sql = "SELECT id, student_id, exam_id, grade FROM student_exam_registration WHERE id = ?";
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
    public StudentExamRegistration findByStudentAndExam(int studentId, int examId) {
        String sql = "SELECT id, student_id, exam_id, grade FROM student_exam_registration WHERE student_id = ? AND exam_id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, examId);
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
    public List<StudentExamRegistration> findByStudentId(int studentId) {
        List<StudentExamRegistration> list = new ArrayList<>();
        String sql = "SELECT id, student_id, exam_id, grade FROM student_exam_registration WHERE student_id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
    public List<StudentExamRegistration> findByExamId(int examId) {
        List<StudentExamRegistration> list = new ArrayList<>();
        String sql = "SELECT id, student_id, exam_id, grade FROM student_exam_registration WHERE exam_id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, examId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    @Override
    public int insert(StudentExamRegistration registration) {
        String sql = "INSERT INTO student_exam_registration (student_id, exam_id, grade) VALUES (?, ?, ?)";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, registration.studentId());
            ps.setInt(2, registration.examId());
            if (registration.grade() != null) {
                ps.setString(3, registration.grade());
            } else {
                ps.setNull(3, Types.VARCHAR);
            }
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
    public boolean update(StudentExamRegistration registration) {
        String sql = "UPDATE student_exam_registration SET student_id = ?, exam_id = ?, grade = ? WHERE id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, registration.studentId());
            ps.setInt(2, registration.examId());
            if (registration.grade() != null) {
                ps.setString(3, registration.grade());
            } else {
                ps.setNull(3, Types.VARCHAR);
            }
            ps.setInt(4, registration.id());
            int updated = ps.executeUpdate();
            return updated > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public boolean deleteById(int id) {
        String sql = "DELETE FROM student_exam_registration WHERE id = ?";
        try (Connection c = Db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            int deleted = ps.executeUpdate();
            return deleted > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    private StudentExamRegistration mapRow(ResultSet rs) throws SQLException {
        return new StudentExamRegistration(
            rs.getInt("id"),
            rs.getInt("student_id"),
            rs.getInt("exam_id"),
            rs.getString("grade")
        );
    }
}
