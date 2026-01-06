package service;

import db.Db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.*;

/**
 * StatisticsService – provides anonymous grade distribution statistics
 * 
 * Responsibilities:
 * - Query aggregated grade data from student_exam_registration
 * - Filter by course and/or exam date
 * - Return statistics grouped by course and date
 * 
 * Privacy:
 * - Statistics are anonymous (no student identifiers)
 * - Only shows aggregated counts per grade
 * 
 * @author Kinga Dorota Dinter
 */
public class StatisticsService {

    /**
     * Represents one row of statistics: course, exam date, and grade distribution
     */
    public static class GradeStatsRow {
        public final int courseId;
        public final String courseCode;
        public final String courseTitle;
        public final LocalDate examDate;
        public final int totalStudents;
        public final Map<String, Integer> gradeCounts; // grade -> count

        public GradeStatsRow(int courseId, String courseCode, String courseTitle, 
                           LocalDate examDate, int totalStudents, Map<String, Integer> gradeCounts) {
            this.courseId = courseId;
            this.courseCode = courseCode;
            this.courseTitle = courseTitle;
            this.examDate = examDate;
            this.totalStudents = totalStudents;
            this.gradeCounts = gradeCounts;
        }
    }

    /**
     * Gets grade statistics, optionally filtered by course and/or exam date.
     * Returns list of rows, each showing grade distribution for one course+date combination.
     * 
     * @param courseId Optional course filter (null = all courses)
     * @param examDate Optional date filter (null = all dates)
     * @return List of statistics rows
     */
    public List<GradeStatsRow> getStats(Integer courseId, LocalDate examDate) {
        // Debug logging can be enabled during development if needed
        // System.out.println("StatisticsService.getStats called with courseId=" + courseId + ", examDate=" + examDate);
        
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT ");
        sql.append("  e.course_id, c.course_code, c.title AS course_title, ");
        sql.append("  e.exam_date, ");
        sql.append("  ser.grade, ");
        sql.append("  COUNT(*) AS count ");
        sql.append("FROM student_exam_registration ser ");
        sql.append("JOIN exam e ON ser.exam_id = e.id ");
        sql.append("JOIN course c ON e.course_id = c.id ");
        sql.append("WHERE 1=1 ");

        List<Object> params = new ArrayList<>();
        
        if (courseId != null) {
            sql.append("AND e.course_id = ? ");
            params.add(courseId);
        }
        
        if (examDate != null) {
            sql.append("AND e.exam_date = ? ");
            params.add(examDate);
        }

        sql.append("GROUP BY e.course_id, c.course_code, c.title, e.exam_date, ser.grade ");
        sql.append("ORDER BY e.exam_date DESC, c.course_code, ser.grade");

        // System.out.println("Executing SQL: " + sql);
        // System.out.println("With params: " + params);

        // Map to collect results: (courseId, examDate) -> GradeStatsRow
        Map<String, GradeStatsRow> map = new LinkedHashMap<>();

        try (Connection con = Db.get();
             PreparedStatement ps = con.prepareStatement(sql.toString())) {

            // Set parameters
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cid = rs.getInt("course_id");
                    String code = rs.getString("course_code");
                    String title = rs.getString("course_title");
                    LocalDate date = rs.getDate("exam_date").toLocalDate();
                    String grade = rs.getString("grade");
                    int count = rs.getInt("count");

                    String key = cid + "|" + date;
                    GradeStatsRow row = map.get(key);
                    
                    if (row == null) {
                        Map<String, Integer> gradeCounts = new HashMap<>();
                        row = new GradeStatsRow(cid, code, title, date, 0, gradeCounts);
                        map.put(key, row);
                    }

                    row.gradeCounts.put(grade, count);
                }
            }
            
            // Calculate total students for each row
            for (GradeStatsRow row : map.values()) {
                int total = row.gradeCounts.values().stream().mapToInt(Integer::intValue).sum();
                // Update total (since it's final, we need to reconstruct)
                GradeStatsRow updated = new GradeStatsRow(
                    row.courseId, row.courseCode, row.courseTitle, 
                    row.examDate, total, row.gradeCounts
                );
                map.put(row.courseId + "|" + row.examDate, updated);
            }

            // System.out.println("Query returned " + map.size() + " statistics rows");
            return new ArrayList<>(map.values());

        } catch (Exception e) {
            System.err.println("Error in StatisticsService.getStats: " + e.getMessage());
            return new ArrayList<>();
        }
    }
}
