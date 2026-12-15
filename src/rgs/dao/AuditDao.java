package rgs.dao;

import rgs.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class AuditDao {

    public record Entry(String timestamp, String username, String action, String details) {}

    public void log(String username, String action, String details) {
        String sql = "INSERT INTO audit_log (username, action, details) VALUES (?, ?, ?)";
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, action);
            ps.setString(3, details);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace(); // a logging problem must never break the app
        }
    }

    /** The newest entries first. */
    public List<Entry> recent(int limit) throws SQLException {
        String sql = "SELECT timestamp, username, action, details FROM audit_log ORDER BY id DESC LIMIT ?";
        List<Entry> list = new ArrayList<>();
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Entry(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)));
                }
            }
        }
        return list;
    }
}