package dao;

import model.CourseSignup;
import java.util.List;

/**
 * Data Access Object for CourseSignup operations.
 * Manages student enrollment in courses.
 *
 * @author Kinga Dorota Dinter
 */
public interface CourseSignupDao {
    
    /** Returns all course signups */
    List<CourseSignup> findAll();
    
    /** Finds a specific signup by id */
    CourseSignup findById(int id);
    
    /** Finds all signups for a specific student */
    List<CourseSignup> findByStudentId(int studentId);
    
    /** Finds all signups for a specific course */
    List<CourseSignup> findByCourseId(int courseId);
    
    /** Finds a specific signup by student and course */
    CourseSignup findByStudentAndCourse(int studentId, int courseId);
    
    /** Inserts a new course signup and returns the generated id */
    int insert(CourseSignup signup);
    
    /** Deletes a course signup by id */
    boolean deleteById(int id);
    
    /** Counts total signups */
    int countAll();
    
    /** Counts signups for a specific student */
    int countByStudentId(int studentId);
    
    /** Counts signups for a specific course */
    int countByCourseId(int courseId);
}

