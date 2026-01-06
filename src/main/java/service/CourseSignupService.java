package service;

import dao.CourseDao;
import dao.CourseSignupDao;
import dao.impl.CourseDaoJdbc;
import dao.impl.CourseSignupDaoJdbc;
import model.Course;
import model.CourseSignup;
import model.Exam;
import service.ExamService;
import service.StudentExamRegistrationService;
import auth.Session;
import dao.StudentDao;
import dao.AccountDao;
import dao.impl.StudentDaoJdbc;
import dao.impl.AccountDaoJdbc;
import model.Account;
import model.Student;
import util.Log;

import java.time.LocalDate;
import java.util.List;

/**
 * Service layer for course signup operations.
 * Manages student enrollment in courses with business logic validation.
 *
 * @author Kinga Dorota Dinter
 */
public class CourseSignupService {
    
    private final CourseSignupDao dao;
    private final CourseDao courseDao;
    private final ExamService examService = new ExamService();
    private final StudentExamRegistrationService registrationService = new StudentExamRegistrationService();
    private final StudentDao studentDao = new StudentDaoJdbc();
    private final AccountDao accountDao = new AccountDaoJdbc();
    
    public CourseSignupService() {
        this.dao = new CourseSignupDaoJdbc();
        this.courseDao = new CourseDaoJdbc();
    }
    
    public CourseSignupService(CourseSignupDao dao) {
        this.dao = dao;
        this.courseDao = new CourseDaoJdbc();
    }
    
    /**
     * Enrolls a student in a course.
     * Prevents duplicate enrollments.
     */
    public CourseSignup enrollStudent(int studentId, int courseId) {
        if (studentId <= 0 || courseId <= 0) {
            return null;
        }
        
        // Check if already enrolled
        CourseSignup existing = dao.findByStudentAndCourse(studentId, courseId);
        if (existing != null) {
            return existing; // Already enrolled
        }
        
        CourseSignup signup = new CourseSignup(0, studentId, courseId, LocalDate.now());
        int id = dao.insert(signup);
        
        if (id > 0) {
            Account actor = Session.getCurrentAccount();
            String actorUsername = actor != null ? actor.username() : ("student" + studentId);
            String auditUsername = Log.buildActorLabel(actorUsername);
            Course course = courseDao.findById(courseId);
            String courseCode = course != null ? course.courseCode() : String.valueOf(courseId);
            String courseTitle = course != null ? course.courseTitle() : "";
            String targetUsername = resolveTargetStudentUsername(studentId);
            Log.audit(auditUsername, "COURSE_SIGNUP", "ENROLL", 
                "Student " + targetUsername + " enrolled in course code: " + courseCode + " - course name: " + courseTitle);
            return new CourseSignup(id, studentId, courseId, LocalDate.now());
        }
        
        return null;
    }
    
    /**
     * Removes a student from a course.
     *
     * Business rules:
     * 1) If the student is still registered for any exams in this course,
     *    the unenroll is blocked and this method returns false. The UI
     *    must instruct the student to withdraw from the exam first.
     * 2) If any of those exam registrations have a non-null grade, the
     *    student is also blocked from withdrawing from the exam itself
     *    (enforced in the exam registration UI), effectively locking both.
     */
    public boolean unenrollStudent(int studentId, int courseId) {
        CourseSignup signup = dao.findByStudentAndCourse(studentId, courseId);
        if (signup == null) {
            return false;
        }

        // Block unenrolling as long as the student is registered for
        // any exams in this course (regardless of grade). The user
        // must explicitly withdraw from the exam first.
        for (Exam exam : examService.findByCourseId(courseId)) {
            if (registrationService.isRegistered(studentId, exam.id())) {
                return false;
            }
        }

        boolean deleted = dao.deleteById(signup.id());
        if (deleted) {
            Account actor = Session.getCurrentAccount();
            String actorUsername = actor != null ? actor.username() : ("student" + studentId);
            String auditUsername = Log.buildActorLabel(actorUsername);
            Course course = courseDao.findById(courseId);
            String courseCode = course != null ? course.courseCode() : String.valueOf(courseId);
            String courseTitle = course != null ? course.courseTitle() : "";
            String targetUsername = resolveTargetStudentUsername(studentId);
            Log.audit(auditUsername, "COURSE_SIGNUP", "UNENROLL", 
                "Student " + targetUsername + " left course code: " + courseCode + " - course name: " + courseTitle);
        }
        return deleted;
    }
    
    /**
     * Checks if a student is enrolled in a course.
     */
    public boolean isStudentEnrolled(int studentId, int courseId) {
        return dao.findByStudentAndCourse(studentId, courseId) != null;
    }
    
    /**
     * Gets all courses a student is enrolled in.
     */
    public List<CourseSignup> getStudentCourses(int studentId) {
        return dao.findByStudentId(studentId);
    }
    
    /**
     * Gets all students enrolled in a course.
     */
    public List<CourseSignup> getCourseStudents(int courseId) {
        return dao.findByCourseId(courseId);
    }
    
    /**
     * Finds a specific signup by id.
     */
    public CourseSignup findById(int id) {
        return dao.findById(id);
    }
    
    /**
     * Gets all signups.
     */
    public List<CourseSignup> findAll() {
        return dao.findAll();
    }

    /**
     * Resolves the target student's username for logging details.
     * Falls back to a simple "student" + id label when no account
     * username is available.
     */
    private String resolveTargetStudentUsername(int studentId) {
        Student student = studentDao.findById(studentId);
        if (student != null) {
            if (student.accountId() > 0) {
                try {
                    Account account = accountDao.findById(student.accountId());
                    if (account != null && account.username() != null && !account.username().isBlank()) {
                        return account.username();
                    }
                } catch (Exception e) {
                    // Logging helpers must never break business flow
                }
            }
            String fullName = (student.firstName() + " " + student.lastName()).trim();
            if (!fullName.isBlank()) {
                return fullName;
            }
        }
        return "student" + studentId;
    }
}
