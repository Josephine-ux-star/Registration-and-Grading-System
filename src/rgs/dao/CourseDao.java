package rgs.dao;

import rgs.db.DatabaseManager;
import rgs.model.Course;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CourseDao {

    public void add(Course c) throws SQLException {
        String sql = "INSERT INTO courses (code, title, credit_hours, capacity, level, semester, programme) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getCode());
            ps.setString(2, c.getTitle());
            ps.setInt(3, c.getCreditHours());
            ps.setInt(4, c.getCapacity());
            ps.setInt(5, c.getLevel());
            ps.setInt(6, c.getSemester());
            ps.setString(7, c.getProgramme());
            ps.executeUpdate();
        }
    }

    public void update(Course c) throws SQLException {
        String sql = "UPDATE courses SET title = ?, credit_hours = ?, capacity = ?, level = ?, "
                + "semester = ?, programme = ? WHERE code = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getTitle());
            ps.setInt(2, c.getCreditHours());
            ps.setInt(3, c.getCapacity());
            ps.setInt(4, c.getLevel());
            ps.setInt(5, c.getSemester());
            ps.setString(6, c.getProgramme());
            ps.setString(7, c.getCode());
            ps.executeUpdate();
        }
    }

    public void delete(String code) throws SQLException {
        String sql = "DELETE FROM courses WHERE code = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            ps.executeUpdate();
        }
    }

    public Course findByCode(String code) throws SQLException {
        String sql = "SELECT * FROM courses WHERE code = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<Course> findAll() throws SQLException {
        String sql = "SELECT * FROM courses ORDER BY level, semester, code";
        List<Course> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public List<Course> search(String keyword) throws SQLException {
        String sql = "SELECT * FROM courses WHERE code LIKE ? OR title LIKE ? ORDER BY level, semester, code";
        String pattern = "%" + keyword + "%";
        List<Course> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    // ---------- Prerequisites ----------

    public List<String> prerequisitesOf(String code) throws SQLException {
        String sql = "SELECT prereq_code FROM prerequisites WHERE course_code = ? ORDER BY prereq_code";
        List<String> list = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(rs.getString(1));
                }
            }
        }
        return list;
    }

    /** Every course with its prerequisites, in one query (used to fill the table). */
    public Map<String, List<String>> allPrerequisites() throws SQLException {
        String sql = "SELECT course_code, prereq_code FROM prerequisites ORDER BY course_code, prereq_code";
        Map<String, List<String>> map = new HashMap<>();
        try (Connection conn = DatabaseManager.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                map.computeIfAbsent(rs.getString(1), key -> new ArrayList<>()).add(rs.getString(2));
            }
        }
        return map;
    }

    /** Replaces the whole list of prerequisites of a course. */
    public void setPrerequisites(String code, List<String> prerequisites) throws SQLException {
        try (Connection conn = DatabaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "DELETE FROM prerequisites WHERE course_code = ?")) {
                    ps.setString(1, code);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO prerequisites (course_code, prereq_code) VALUES (?, ?)")) {
                    for (String prerequisite : prerequisites) {
                        ps.setString(1, code);
                        ps.setString(2, prerequisite);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** How many registration records exist for this course (used to warn before deleting). */
    public int registrationCount(String code) throws SQLException {
        String sql = "SELECT COUNT(*) FROM enrollments WHERE course_code = ?";
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private Course map(ResultSet rs) throws SQLException {
        return new Course(
                rs.getString("code"),
                rs.getString("title"),
                rs.getInt("credit_hours"),
                rs.getInt("capacity"),
                rs.getInt("level"),
                rs.getInt("semester"),
                rs.getString("programme"));
    }
}