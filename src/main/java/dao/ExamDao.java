package dao;

import model.Exam;
import java.util.List;

/**
 * Data Access Object for Exam operations.
 * Defines contract for exam CRUD and queries.
 *
 * @author Jack Christian Lund 
 */
public interface ExamDao {
    List<Exam> findAll();
    Exam findById(int id);
    int countAll();
    int insert(Exam exam);
    boolean update(Exam exam);
    boolean deleteById(int id);
    List<Exam> findByCourseSignupId(int courseSignupId);
}
