package rgs.dao;

import rgs.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class RegistrationDao {

    /** One course a student has registered, with its scores (if any). */
    public record Registration(int id, String studentId, String courseCode, String courseTitle,
                               int credits, String semester, Double ca, Double attendance,
                               Double exam, String status) {

        public boolean hasScores() {
            return ca != null || attendance != null || exam != null || status != null;
        }

        public boolean isGraded() {
            return ca != null && attendance != null && exam != null;
        }

        public double total() {
            return (ca == null ? 0 : ca) + (attendance == null ? 0 : attendance) + (exam == null ? 0 : exam);
        }

        /** Passed: fully graded, with a total of at least 50 (UMaT pass mark). */
        public boolean passed() {
            return status == null && isGraded() && total() >= 50;
        }

        /** Trailing: failed (below 50) or incomplete (I, I*, I#). */
        public boolean trailing() {
            return status != null || (isGraded() && total() < 50);
        }
    }

    private static final String SELECT =
            "SELECT e.id, e.student_id, e.course_code, c.title, c.credit_hours, e.semester, "
                    + "e.ca_score, e.attendance_score, e.exam_score, e.status "
                    + "FROM enrollments e JOIN courses c ON c.code = e.course_code ";

    /** Every registration of a student, newest first. */
    public List<Registration> forStudent(String studentId) throws SQLException {
        return query(SELECT + "WHERE e.student_id = ? ORDER BY e.id DESC", studentId);
    }

    public List<Registration> forStudentInSemester(String studentId, String semester) throws SQLException {
        return query(SELECT + "WHERE e.student_id = ? AND e.semester = ? ORDER BY e.course_code",
                studentId, semester);
    }

    /** How many students are registered for a course in a semester (used for the capacity check). */
    public int countForCourse(String courseCode, String semester) throws SQLException {
        String sql = "SELECT COUNT(*) FROM enrollments WHERE course_code = ? AND semester = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, courseCode);
            ps.setString(2, semester);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void add(String studentId, String courseCode, String semester) throws SQLException {
        String sql = "INSERT INTO enrollments (student_id, course_code, semester) VALUES (?, ?, ?)";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.setString(2, courseCode);
            ps.setString(3, semester);
            ps.executeUpdate();
        }
    }

    public void remove(int id) throws SQLException {
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM enrollments WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private List<Registration> query(String sql, String... parameters) throws SQLException {
        List<Registration> list = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                ps.setString(i + 1, parameters[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Registration(
                            rs.getInt("id"),
                            rs.getString("student_id"),
                            rs.getString("course_code"),
                            rs.getString("title"),
                            rs.getInt("credit_hours"),
                            rs.getString("semester"),
                            number(rs, "ca_score"),
                            number(rs, "attendance_score"),
                            number(rs, "exam_score"),
                            rs.getString("status")));
                }
            }
        }
        return list;
    }

    private static Double number(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }
}