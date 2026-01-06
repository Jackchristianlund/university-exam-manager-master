package service;

import dao.CourseDao;
import dao.impl.CourseDaoJdbc;
import model.Course;
import util.Log;
import service.AuthorizationService;

import java.util.List;
import java.util.Objects;

/**
 * CourseService – business logic layer for courses.
 *
 * Responsibilities:
 * - Normalizes and validates course fields
 * - Provides paginated and searchable read operations
 * - Delegates all database operations to CourseDao
 * - Mirrors the behavior of AdminService for consistency
 *
 * @author Viktor Eliassen
 */
public class CourseService {

    private final CourseDao courseDao;
    private final AuthorizationService authorizationService = new AuthorizationService();

    /** Default constructor using JDBC implementation */
    public CourseService() {
        this(new CourseDaoJdbc());
    }

    /** Dependency–injection friendly constructor */
    public CourseService(CourseDao courseDao) {
        this.courseDao = Objects.requireNonNull(courseDao, "courseDao");
    }

    // ---------------------------------------------------------------------
    // READ
    // ---------------------------------------------------------------------

    public int countCourses(String query) throws Exception {
        authorizationService.requireAdmin();
        String q = normalizeQuery(query);
        if (q.isEmpty()) {
            return courseDao.countAll();
        } else {
            return courseDao.countByQuery(q);
        }
    }

    /** Returns a page of courses (1-based page index). */
    public List<Course> getCoursesPage(int page,
                                       int pageSize,
                                       String query,
                                       String orderBy,
                                       boolean ascending) throws Exception {
                        authorizationService.requireAdmin();

        int safePage     = Math.max(1, page);
        int safePageSize = Math.max(1, pageSize);
        int offset       = (safePage - 1) * safePageSize;

        String q  = normalizeQuery(query);
        String ob = sanitizeOrderBy(orderBy);
        boolean asc = ascending;

        if (q.isEmpty()) {
            return courseDao.findPage(safePageSize, offset, ob, asc);
        } else {
            return courseDao.findPageByQuery(q, safePageSize, offset, ob, asc);
        }
    }

    // ---------------------------------------------------------------------
    // CREATE
    // ---------------------------------------------------------------------

    public Course createCourse(int credits,
                               int teacherId,
                               String courseCode,
                               String courseTitle,
                               String semester,
                               int semesterYear) throws Exception {
                    authorizationService.requireAdmin();

        int cr = Math.max(0, credits);
        int tId = Math.max(0, teacherId);

        String code  = normalizeCode(courseCode);
        String title = normalizeName(courseTitle);
        String sem   = normalizeSemester(semester);
        int semYear  = Math.max(2000, semesterYear); // simple lower bound

        if (code.isEmpty() || title.isEmpty() || sem.isEmpty()) {
            return null;
        }

        // Ensure course code uniqueness before hitting the database so
        // we can show a clean validation message instead of a SQL error.
        for (Course existing : courseDao.findAll()) {
            if (existing.courseCode().equalsIgnoreCase(code)) {
                return null;
            }
        }

        Course toInsert = new Course(0, cr, tId, code, title, sem, semYear);
        int newId = courseDao.insert(toInsert);

        if (newId > 0) {
            Log.audit("(system)", "COURSE", "CREATE",
                "Created course: " + code + " - " + title +
                    " (semester " + sem + " " + semYear + ")" +
                    " (ID: " + newId + ")");
            return new Course(newId, cr, tId, code, title, sem, semYear);
        }
        return null;
    }

    /**
     * Finds a single course by id or returns null when not found.
     */
    public Course findById(int id) {
        if (id <= 0) {
            return null;
        }
        return courseDao.findById(id);
    }

    /**
     * Returns all courses without filtering. Used for simple dropdowns
     * where we do not need paging or search.
     */
    public List<Course> findAll() {
        return courseDao.findAll();
    }

    // ---------------------------------------------------------------------
    // UPDATE
    // ---------------------------------------------------------------------

    public boolean updateCourse(Course updated) throws Exception {
        authorizationService.requireAdmin();
        if (updated == null || updated.id() <= 0) return false;

        int cr  = Math.max(0, updated.credits());
        int tId = Math.max(0, updated.teacherId());

        String code  = normalizeCode(updated.courseCode());
        String title = normalizeName(updated.courseTitle());
        String sem   = normalizeSemester(updated.semester());
        int semYear  = Math.max(2000, updated.semesterYear());

        if (code.isEmpty() || title.isEmpty() || sem.isEmpty()) {
            return false;
        }

        courseDao.update(new Course(updated.id(), cr, tId, code, title, sem, semYear));
        Log.audit("(system)", "COURSE", "UPDATE",
            "Updated course ID: " + updated.id() +
                " (" + code + ", semester " + sem + " " + semYear + ")");
        return true;
    }

    // ---------------------------------------------------------------------
    // DELETE
    // ---------------------------------------------------------------------

    public boolean deleteCourse(int id) throws Exception {
        authorizationService.requireAdmin();
        if (id <= 0) return false;
        boolean deleted = courseDao.deleteById(id);
        if (deleted) {
            Log.audit("(system)", "COURSE", "DELETE", "Deleted course ID: " + id);
        }
        return deleted;
    }

    // ---------------------------------------------------------------------
    // Helpers – normalizing & validating
    // ---------------------------------------------------------------------

    private static String normalizeName(String s) {
        if (s == null) return "";
        String t = s.trim();
        return t.isEmpty() ? "" : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    private static String normalizeCode(String s) {
        if (s == null) return "";
        String t = s.trim().toUpperCase();
        // Example: allow only A–Z + digits
        return t.matches("[A-Z0-9-]+") ? t : "";
    }

    private static String normalizeQuery(String s) {
        return (s == null || s.isBlank()) ? "" : s.trim();
    }

    private static String normalizeSemester(String s) {
        if (s == null) return "";
        String v = s.trim().toUpperCase();
        if ("SPRING".equals(v) || "AUTUMN".equals(v)) {
            return v;
        }
        return "";
    }

    /** Whitelist columns to avoid SQL-injection-by-column-name. */
    private static String sanitizeOrderBy(String orderBy) {
        if (orderBy == null) return "name";
        switch (orderBy) {
            case "name":
            case "code":
            case "credits":
                return orderBy;
            default:
                return "name";
        }
    }
}
