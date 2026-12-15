package rgs.dao;

import rgs.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ResultsDao {

    public record CourseOption(String code, String title) {
        @Override
        public String toString() {
            return code + "   " + title;
        }
    }

    /** One student's registration for a course, with the marks entered so far. */
    public record RosterEntry(int id, String studentId, String name,
                              Double ca, Double attendance, Double exam, String status) {

        public boolean graded() {
            return ca != null && attendance != null && exam != null && status == null;
        }

        public double total() {
            return (ca == null ? 0 : ca) + (attendance == null ? 0 : attendance) + (exam == null ? 0 : exam);
        }
    }

    /** Courses that have at least one registration in the semester. */
    public List<CourseOption> coursesRegistered(String semester) throws SQLException {
        String sql = "SELECT DISTINCT e.course_code, c.title FROM enrollments e "
                + "JOIN courses c ON c.code = e.course_code WHERE e.semester = ? ORDER BY e.course_code";
        List<CourseOption> list = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new CourseOption(rs.getString(1), rs.getString(2)));
                }
            }
        }
        return list;
    }

    /** The students registered for a course in a semester. */
    public List<RosterEntry> roster(String courseCode, String semester) throws SQLException {
        String sql = "SELECT e.id, e.student_id, s.name, e.ca_score, e.attendance_score, e.exam_score, e.status "
                + "FROM enrollments e JOIN students s ON s.student_id = e.student_id "
                + "WHERE e.course_code = ? AND e.semester = ? ORDER BY s.name";
        List<RosterEntry> list = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, courseCode);
            ps.setString(2, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new RosterEntry(
                            rs.getInt("id"),
                            rs.getString("student_id"),
                            rs.getString("name"),
                            number(rs, "ca_score"),
                            number(rs, "attendance_score"),
                            number(rs, "exam_score"),
                            rs.getString("status")));
                }
            }
        }
        return list;
    }

    public void saveScores(int id, Double ca, Double attendance, Double exam, String status)
            throws SQLException {
        String sql = "UPDATE enrollments SET ca_score = ?, attendance_score = ?, exam_score = ?, status = ? "
                + "WHERE id = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            setNullable(ps, 1, ca);
            setNullable(ps, 2, attendance);
            setNullable(ps, 3, exam);
            ps.setString(4, status);
            ps.setInt(5, id);
            ps.executeUpdate();
        }
    }

    private static void setNullable(PreparedStatement ps, int position, Double value) throws SQLException {
        if (value == null) {
            ps.setNull(position, Types.REAL);
        } else {
            ps.setDouble(position, value);
        }
    }

    private static Double number(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }
}