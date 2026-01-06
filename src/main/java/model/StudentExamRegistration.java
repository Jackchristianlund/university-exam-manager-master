package model;

/**
 * Represents a student's registration for a specific exam.
 *
 * @author Jack Christian Lund
 * Maps to the student_exam_registration table.
 */
public record StudentExamRegistration(
    int id,
    int studentId,
    int examId,
    String grade
) {
}
