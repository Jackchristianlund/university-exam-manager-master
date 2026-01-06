package model;

import java.time.LocalDate;

/**
 * Represents a student's enrollment in a course.
 * Maps to the course_signup table.
 *
 * @author Kinga Dorota Dinter
 */
public record CourseSignup(
    int id,
    int studentId,
    int courseId,
    LocalDate enrollmentDate
) {
}

