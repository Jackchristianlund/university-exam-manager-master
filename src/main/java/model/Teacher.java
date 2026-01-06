package model;

/**
 * Represents a teacher in the university system.
 *
 * @author Kinga Dorota Dinter
 */
//public class Teacher {

	public record Teacher(
		int id,        
		int accountId,    // Database-assigned primary key
		String firstName,  // Teacher given name
		String lastName,   // Teacher family name
		String department, // Teacher department
		String email       // Teacher email address for display/lookup
) {

	    /**
	     * Computes the student's full name for display.
	     * Handles null values safely and avoids trailing spaces.
	     *
	     * @return - full name in "First Last" format (or whichever parts exist)
	     */
	    public String fullName() {
			String fn = firstName == null ? "" : firstName;
			String ln = lastName == null ? "" : lastName;
	        String space = (fn.isEmpty() || ln.isEmpty()) ? "" : " ";
	        return fn + space + ln;
	    }
	}

//}

