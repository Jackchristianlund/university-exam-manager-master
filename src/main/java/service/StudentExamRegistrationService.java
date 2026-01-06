package service;

import auth.Session;
import dao.StudentExamRegistrationDao;
import dao.StudentDao;
import dao.AccountDao;
import dao.CourseDao;
import dao.impl.StudentExamRegistrationDaoJdbc;
import dao.impl.StudentDaoJdbc;
import dao.impl.AccountDaoJdbc;
import dao.impl.CourseDaoJdbc;
import model.Account;
import model.Exam;
import model.StudentExamRegistration;
import model.Student;
import model.Course;
import util.Log;

import java.util.List;

/**
 * Service layer for student exam registrations and grades.
 * Handles business logic around exam signups and grading.
 * @author Jack Christian Lund
 */
public class StudentExamRegistrationService {

    private final StudentExamRegistrationDao dao = new StudentExamRegistrationDaoJdbc();
    private final StudentDao studentDao = new StudentDaoJdbc();
    private final AccountDao accountDao = new AccountDaoJdbc();
    private final CourseDao courseDao = new CourseDaoJdbc();

    public StudentExamRegistration findByStudentAndExam(int studentId, int examId) {
        return dao.findByStudentAndExam(studentId, examId);
    }

    public List<StudentExamRegistration> findByStudentId(int studentId) {
        return dao.findByStudentId(studentId);
    }

    public List<StudentExamRegistration> findByExamId(int examId) {
        return dao.findByExamId(examId);
    }

    /**
     * Checks if a student is registered for a given exam.
     */
    public boolean isRegistered(int studentId, int examId) {
        if (studentId <= 0 || examId <= 0) {
            return false;
        }
        return dao.findByStudentAndExam(studentId, examId) != null;
    }

    public StudentExamRegistration register(int studentId, Exam exam) {
        if (studentId <= 0 || exam == null || exam.id() <= 0) {
            return null;
        }

        StudentExamRegistration existing = dao.findByStudentAndExam(studentId, exam.id());
        if (existing != null) {
            return existing;
        }

        StudentExamRegistration reg = new StudentExamRegistration(0, studentId, exam.id(), null);
        int id = dao.insert(reg);
        if (id > 0) {
                Account actor = Session.getCurrentAccount();
                String actorUsername = actor != null ? actor.username() : ("student" + studentId);
                String auditUsername = Log.buildActorLabel(actorUsername);
                String targetUsername = resolveTargetStudentUsername(studentId);
                String courseLabel = resolveCourseLabel(exam);
                Log.audit(auditUsername, "EXAM", "REGISTER",
                    "Student " + targetUsername + " registered for exam " + exam.id() + " in " + courseLabel);
            return new StudentExamRegistration(id, studentId, exam.id(), null);
        }
        return null;
    }

    public boolean withdraw(int studentId, Exam exam) {
        if (studentId <= 0 || exam == null || exam.id() <= 0) {
            return false;
        }
        StudentExamRegistration existing = dao.findByStudentAndExam(studentId, exam.id());
        if (existing == null) {
            return false;
        }
        boolean deleted = dao.deleteById(existing.id());
        if (deleted) {
            Account actor = Session.getCurrentAccount();
            String actorUsername = actor != null ? actor.username() : ("student" + studentId);
                String auditUsername = Log.buildActorLabel(actorUsername);
                String targetUsername = resolveTargetStudentUsername(studentId);
                String courseLabel = resolveCourseLabel(exam);
                Log.audit(auditUsername, "EXAM", "WITHDRAW",
                    "Student " + targetUsername + " withdrew from exam " + exam.id() + " in " + courseLabel);
        }
        return deleted;
    }

    /**
     * Resolves the target student's username for logging details.
     * Reuses the same Account.username lookup as course signups so
     * audit lines stay consistent across domains.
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

    public boolean setGrade(int studentId, Exam exam, String grade) {
        if (studentId <= 0 || exam == null || exam.id() <= 0) {
            return false;
        }
        StudentExamRegistration existing = dao.findByStudentAndExam(studentId, exam.id());
        if (existing == null) {
            // auto-register if missing
            existing = register(studentId, exam);
            if (existing == null) {
                return false;
            }
        }
        StudentExamRegistration updated = new StudentExamRegistration(
            existing.id(), existing.studentId(), existing.examId(), grade);
        boolean success = dao.update(updated);
        
        if (success) {
            Account actor = Session.getCurrentAccount();
            String actorUsername = actor != null ? actor.username() : "(system)";
            String auditUsername = Log.buildActorLabel(actorUsername);
            String targetUsername = resolveTargetStudentUsername(studentId);
            String courseLabel = resolveCourseLabel(exam);
            String oldGrade = existing.grade() != null ? existing.grade() : "null";
            String newGrade = grade != null ? grade : "null";
            Log.audit(auditUsername, "EXAM", "SET_GRADE",
                "Grade set for student " + targetUsername + " in exam " + exam.id() + 
                " (" + courseLabel + "): " + oldGrade + " -> " + newGrade);
        }
        
        return success;
    }

    public boolean clearGrade(int studentId, Exam exam) {
        if (studentId <= 0 || exam == null || exam.id() <= 0) {
            return false;
        }
        StudentExamRegistration existing = dao.findByStudentAndExam(studentId, exam.id());
        if (existing != null && existing.grade() != null) {
            String oldGrade = existing.grade();
            boolean success = setGrade(studentId, exam, null);
            if (success) {
                Account actor = Session.getCurrentAccount();
                String actorUsername = actor != null ? actor.username() : "(system)";
                String auditUsername = Log.buildActorLabel(actorUsername);
                String targetUsername = resolveTargetStudentUsername(studentId);
                String courseLabel = resolveCourseLabel(exam);
                Log.audit(auditUsername, "EXAM", "CLEAR_GRADE",
                    "Grade cleared for student " + targetUsername + " in exam " + exam.id() + 
                    " (" + courseLabel + "): " + oldGrade + " -> null");
            }
            return success;
        }
        return setGrade(studentId, exam, null);
    }

    /**
     * Builds a human-readable course label for exam logging, matching
     * the style used in COURSE_SIGNUP entries.
     */
    private String resolveCourseLabel(Exam exam) {
        try {
            Course course = courseDao.findById(exam.courseId());
            if (course != null) {
                String code = course.courseCode();
                String title = course.courseTitle();
                return "course code: " + code + " - course name: " + title;
            }
        } catch (Exception e) {
            // Logging helpers must never break business flow
        }
        return "course " + exam.courseId();
    }
}
