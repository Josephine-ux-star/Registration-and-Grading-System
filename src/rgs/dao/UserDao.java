package rgs.dao;

import rgs.db.DatabaseManager;
import rgs.model.User;
import rgs.service.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class UserDao {

    public boolean anyUsers() throws SQLException {
        try (Connection c = DatabaseManager.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            rs.next();
            return rs.getInt(1) > 0;
        }
    }

    public void add(String username, String passwordHash, String role, String studentId) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, role, student_id) VALUES (?, ?, ?, ?)";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, role);
            ps.setString(4, studentId);
            ps.executeUpdate();
        }
    }

    /** Returns the user if the username and password are right, otherwise null. */
    public User authenticate(String username, String password) throws SQLException {
        String sql = "SELECT username, password_hash, role, student_id FROM users "
                + "WHERE username = ? COLLATE NOCASE";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && PasswordHasher.verify(password, rs.getString("password_hash"))) {
                    return new User(rs.getString("username"), rs.getString("role"), rs.getString("student_id"));
                }
                return null;
            }
        }
    }
}