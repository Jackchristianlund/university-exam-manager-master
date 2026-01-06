package dao;

import model.Teacher;
import java.util.List;

/**
 * Data access interface for teachers.
 *
 * Responsibilities:
 * - Provides read and write operations for the teacher table.
 * - Exposes paging, search, and server-side sorting for large datasets.
 *
 * Authorization:
 * - Not handled here. Enforced by the service layer.
 * @author Kinga Dorota Dinter 
 */
public interface TeacherDao {
	/** Returns all teachers ordered by first and last name. (Small datasets / debugging) */
	List<Teacher> findAll();
	
	/** Finds a teacher by their account ID */
	Teacher findByAccountId(int accountId);
	
	/** Returns total number of teacher rows (no filter). */
	int countAll();
	
	/** Returns total number of teacjer rows that match a free-text query. */
	int countByQuery(String query);
	
		 /**
		 * Returns a page ordered by the provided server-side sort.
		 *
		 * @param limit   number of rows to return (page size)
	     * @param offset  number of rows to skip ( (page-1) * pageSize )
	     * @param orderBy server column key ("first_name", "last_name", "email")
	     * @param asc     true for ascending, false for descending
	     */
	    List<Teacher> findPage(int limit, int offset, String orderBy, boolean asc);

	    /**
	     * Returns a filtered page ordered by the provided server-side sort.
	     *
	     * @param query   free-text query for first_name, last_name, or email
	     * @param limit   number of rows to return
	     * @param offset  number of rows to skip
	     * @param orderBy server column key ("first_name", "last_name", "email")
	     * @param asc     true for ascending, false for descending
	     */
	    List<Teacher> findPageByQuery(String query, int limit, int offset, String orderBy, boolean asc);

	    /** Updates an existing student row by id. Returns true on one-row update. */
	    boolean update(Teacher s);

	    /** Deletes a student by id. Returns true on one-row delete. */
	    boolean deleteById(int id);

	    /**
	     * Inserts a new student and returns the generated id (or -1 on failure).
	     * Expected to set: first_name, last_name, email.
	     */
	    int insert(Teacher s);
	    /**
         * Updates only the account id for an existing student.
         *
         * @param teacherId  - id of the student row to update
         * @param accountId  - id of the linked account (foreign key)
         * @return true when exactly one row was updated
         */
        boolean updateAccountId(int teacherId, int accountId);
}
	



