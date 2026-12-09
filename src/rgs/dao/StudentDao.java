package rgs.dao;

import rgs.db.DatabaseManager;
import rgs.model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class StudentDao {

    public void add(Student s) throws SQLException {
        String sql = "INSERT INTO students (student_id, name, program, level, email, award_type) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getStudentId());
            ps.setString(2, s.getName());
            ps.setString(3, s.getProgram());
            ps.setInt(4, s.getLevel());
            ps.setString(5, s.getEmail());
            ps.setString(6, s.getAwardType());
            ps.executeUpdate();
        }
    }

    public void update(Student s) throws SQLException {
        String sql = "UPDATE students SET name = ?, program = ?, level = ?, email = ?, award_type = ? "
                + "WHERE student_id = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getName());
            ps.setString(2, s.getProgram());
            ps.setInt(3, s.getLevel());
            ps.setString(4, s.getEmail());
            ps.setString(5, s.getAwardType());
            ps.setString(6, s.getStudentId());
            ps.executeUpdate();
        }
    }

    public void delete(String studentId) throws SQLException {
        String sql = "DELETE FROM students WHERE student_id = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.executeUpdate();
        }
    }

    public Student findById(String studentId) throws SQLException {
        String sql = "SELECT * FROM students WHERE student_id = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<Student> findAll() throws SQLException {
        String sql = "SELECT * FROM students ORDER BY name";
        List<Student> list = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public List<Student> search(String keyword) throws SQLException {
        String sql = "SELECT * FROM students WHERE student_id LIKE ? OR name LIKE ? OR program LIKE ? "
                + "ORDER BY name";
        String pattern = "%" + keyword + "%";
        List<Student> list = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    /** All index numbers that begin with the given prefix (used to find the next free number). */
    public List<String> idsStartingWith(String prefix) throws SQLException {
        String sql = "SELECT student_id FROM students WHERE student_id LIKE ?";
        List<String> ids = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getString(1));
                }
            }
        }
        return ids;
    }

    /** True if a student with the same name, programme and level is already registered. */
    public boolean existsSimilar(String name, String programme, int level) throws SQLException {
        String sql = "SELECT COUNT(*) FROM students WHERE LOWER(name) = LOWER(?) AND program = ? AND level = ?";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, programme);
            ps.setInt(3, level);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** Changes a student's index number everywhere it is used (registrations, results, login account). */
    public void changeId(String oldId, String newId) throws SQLException {
        try (Connection c = DatabaseManager.getConnection()) {
            try (java.sql.Statement st = c.createStatement()) {
                st.execute("PRAGMA foreign_keys = OFF"); // the number is changed in all tables below
            }
            c.setAutoCommit(false);
            try {
                for (String sql : new String[]{
                        "UPDATE enrollments SET student_id = ? WHERE student_id = ?",
                        "UPDATE users SET student_id = ? WHERE student_id = ?",
                        "UPDATE students SET student_id = ? WHERE student_id = ?"}) {
                    try (PreparedStatement ps = c.prepareStatement(sql)) {
                        ps.setString(1, newId);
                        ps.setString(2, oldId);
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }
    private Student map(ResultSet rs) throws SQLException {
        return new Student(
                rs.getString("student_id"),
                rs.getString("name"),
                rs.getString("program"),
                rs.getInt("level"),
                rs.getString("email"),
                rs.getString("award_type"));
    }
}