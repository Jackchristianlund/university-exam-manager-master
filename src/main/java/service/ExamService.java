package service;

import dao.ExamDao;
import dao.impl.ExamDaoJdbc;
import model.Exam;

import java.util.List;

/**
 * Service layer for exam operations.
 * Delegates to ExamDao and provides business logic.
 *
 * @author Jack Christian Lund
 */
public class ExamService {
    private final ExamDao dao = new ExamDaoJdbc();

    public List<Exam> findAll() {
        return dao.findAll();
    }

    public Exam findById(int id) {
        return dao.findById(id);
    }

    public int countAll() {
        return dao.countAll();
    }

    public int create(Exam exam) {
        return dao.insert(exam);
    }

    public boolean update(Exam exam) {
        return dao.update(exam);
    }

    public boolean delete(int id) {
        return dao.deleteById(id);
    }

    public List<Exam> findByCourseSignupId(int courseSignupId) {
        return dao.findByCourseSignupId(courseSignupId);
    }

    /**
     * Finds all exams for a given course.
     *
     * This is the course-based variant used by the
     * student exam registration and admin exam screens.
     *
     * @param courseId - id of the course
     * @return list of exams for that course (may be empty)
     */
    public List<Exam> findByCourseId(int courseId) {
        // Temporary implementation: reuse existing DAO method
        // when exams are strictly course based.
        return dao.findAll().stream()
                .filter(exam -> exam.courseId() == courseId)
                .toList();
    }
}

