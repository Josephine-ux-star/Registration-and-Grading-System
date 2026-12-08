package rgs.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {

    private static final String URL = "jdbc:sqlite:rgs.db";

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(URL);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

    public static void initialize() {
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {

            st.execute("""
                CREATE TABLE IF NOT EXISTS students (
                    student_id TEXT PRIMARY KEY,
                    name       TEXT NOT NULL,
                    program    TEXT NOT NULL,
                    level      INTEGER NOT NULL CHECK (level BETWEEN 100 AND 800),
                    email      TEXT
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS courses (
                    code         TEXT PRIMARY KEY,
                    title        TEXT NOT NULL,
                    credit_hours INTEGER NOT NULL CHECK (credit_hours > 0),
                    capacity     INTEGER NOT NULL CHECK (capacity > 0)
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS prerequisites (
                    course_code TEXT NOT NULL,
                    prereq_code TEXT NOT NULL,
                    PRIMARY KEY (course_code, prereq_code),
                    FOREIGN KEY (course_code) REFERENCES courses(code) ON DELETE CASCADE,
                    FOREIGN KEY (prereq_code) REFERENCES courses(code) ON DELETE CASCADE
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS enrollments (
                    id          INTEGER PRIMARY KEY AUTOINCREMENT,
                    student_id  TEXT NOT NULL,
                    course_code TEXT NOT NULL,
                    semester    TEXT NOT NULL,
                    class_score REAL CHECK (class_score BETWEEN 0 AND 40),
                    exam_score  REAL CHECK (exam_score BETWEEN 0 AND 60),
                    UNIQUE (student_id, course_code, semester),
                    FOREIGN KEY (student_id)  REFERENCES students(student_id) ON DELETE CASCADE,
                    FOREIGN KEY (course_code) REFERENCES courses(code) ON DELETE CASCADE
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS grade_scale (
                    letter      TEXT PRIMARY KEY,
                    min_score   REAL NOT NULL,
                    grade_point REAL NOT NULL
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    username      TEXT PRIMARY KEY,
                    password_hash TEXT NOT NULL,
                    role          TEXT NOT NULL CHECK (role IN ('ADMIN', 'LECTURER', 'STUDENT')),
                    student_id    TEXT,
                    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS audit_log (
                    id        INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestamp TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    username  TEXT NOT NULL,
                    action    TEXT NOT NULL,
                    details   TEXT
                )
                """);

            // Default grading scale (you can change these numbers later)
            st.execute("""
                INSERT OR IGNORE INTO grade_scale (letter, min_score, grade_point) VALUES
                    ('A', 80, 4.0),
                    ('B+', 75, 3.5),
                    ('B', 70, 3.0),
                    ('C+', 65, 2.5),
                    ('C', 60, 2.0),
                    ('D+', 55, 1.5),
                    ('D', 50, 1.0),
                    ('F', 0, 0.0)
                """);

        } catch (SQLException e) {
            throw new RuntimeException("Could not set up the database", e);
        }
    }
}