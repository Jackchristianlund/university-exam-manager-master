package model;

import java.time.LocalDate;

/**
 * Represents a course-level exam event from the exam table.
 *
 * An exam belongs to a course, is scheduled in a specific room,
 * and happens on a given date. Student registrations and grades
 * are stored separately in the student_exam_registration table.
 *
 * @author Jack Christian Lund
 */
public record Exam(
    int id,
    int courseId,
    int roomId,
    LocalDate examDate
) {
}
