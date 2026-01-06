// Represents data objects such as Student or Course.
// Plain Java class (fields + getters/setters), no UI or DB code.
package model;

//public class Course {}
/**
 
 * @author Viktor Eliassen
 */
public record Course(
    int id,            // Database-assigned primary key
    int credits,       // Credits awarded by course
    int teacherId,     // Id of teacher holding the course
    String courseCode, // Short code of course, example (OAP200V)
    String courseTitle,// Name of course, example (Object Oriented Programming)
    String semester,   // SPRING or AUTUMN
    int semesterYear   // Year the course belongs to (e.g., 2025)
) {

    /**
     * Computes the course's code and name for display.
     * Handles null values safely and avoids trailing spaces.
     *
     */
    public String fullName() {
        String code = courseCode == null ? "" : courseCode;
        String title = courseTitle == null ? "" : courseTitle;
        String space = (code.isEmpty() || title.isEmpty()) ? "" : " ";
        return code + space + title;
    }
}