package dao;

import model.StudentExamRegistration;
import java.util.List;

/**
 * DAO for student_exam_registration rows.
 * @author Jack Christian Lund
 */
public interface StudentExamRegistrationDao {

    StudentExamRegistration findById(int id);

    StudentExamRegistration findByStudentAndExam(int studentId, int examId);

    List<StudentExamRegistration> findByStudentId(int studentId);

    List<StudentExamRegistration> findByExamId(int examId);

    int insert(StudentExamRegistration registration);

    boolean update(StudentExamRegistration registration);

    boolean deleteById(int id);
}
