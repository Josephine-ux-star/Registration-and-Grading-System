package rgs.dao;

import rgs.db.DatabaseManager;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public class StatsDao {

    private static final List<String> ALLOWED_TABLES =
            List.of("students", "courses", "enrollments", "users");

    public int count(String table) throws SQLException {
        if (!ALLOWED_TABLES.contains(table)) {
            throw new IllegalArgumentException("Table not allowed: " + table);
        }
        try (Connection c = DatabaseManager.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}