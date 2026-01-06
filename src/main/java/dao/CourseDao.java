package dao;

import model.Course;
import java.util.List;

/**
 * Data access interface for courses.
 *
 * Responsibilities:
 * - Provides read and write operations for the student table.
 * - Exposes paging, search, and server-side sorting for large datasets.
 *
 *
 * @author Viktor Eliassen
 */
public interface CourseDao {

    /** Returns all courses ordered by course name. (Small datasets / debugging) */
    List<Course> findAll();
    
    /** Finds a course by id */
    Course findById(int id);
    
    /** Finds all courses taught by a specific teacher */
    List<Course> findByTeacherId(int teacherId);

    /** Returns total number of course rows (no filter). */
    int countAll();

    /** Returns total number of course rows that match a free-text query. */
    int countByQuery(String query);

    /**
     * Returns a page ordered by the provided server-side sort.
     *
     * @param limit   number of rows to return (page size)
     * @param offset  number of rows to skip ( (page-1) * pageSize )
     * @param orderBy server column key ("first_name", "last_name", "email")
     * @param asc     true for ascending, false for descending
     */
    List<Course> findPage(int limit, int offset, String orderBy, boolean asc);

    /**
     * Returns a filtered page ordered by the provided server-side sort.
     *
     * @param query   free-text query for first_name, last_name, or email
     * @param limit   number of rows to return
     * @param offset  number of rows to skip
     * @param orderBy server column key ("first_name", "last_name", "email")
     * @param asc     true for ascending, false for descending
     */
    List<Course> findPageByQuery(String query, int limit, int offset, String orderBy, boolean asc);

    /** Updates an existing course row by id. Returns true on one-row update. */
    boolean update(Course c);

    /** Deletes a course by id. Returns true on one-row delete. */
    boolean deleteById(int id);

    /**
     * Inserts a new course and returns the generated id (or -1 on failure).
     *
     * @param c course to insert
     * @return generated primary key, or -1 on failure
     */
    int insert(Course c);

    /**
     * Updates the teacher id for an existing course.
     *
     * @param courseId  id of the course row to update
     * @param teacherId id of the teacher to link to the course
     * @return true when exactly one row was updated
     */
    boolean updateAccountId(int courseId, int teacherId);
}
