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