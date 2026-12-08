package rgs;

import rgs.db.DatabaseManager;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

public class DbSetupTest {
    public static void main(String[] args) throws Exception {
        DatabaseManager.initialize();

        try (Connection c = DatabaseManager.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'")) {
            System.out.println("Tables in the database:");
            while (rs.next()) {
                System.out.println(" - " + rs.getString("name"));
            }
        }
    }
}