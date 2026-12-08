package rgs.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {

    private static final String URL = "jdbc:sqlite:umat.db";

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
                    email      TEXT,
                    award_type TEXT NOT NULL DEFAULT 'DEGREE'
                               CHECK (award_type IN ('DEGREE', 'DIPLOMA', 'CERTIFICATE'))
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

            // UMaT assessment: continuous assessment 30 + attendance 10 + exam 60 = 100
            st.execute("""
                CREATE TABLE IF NOT EXISTS enrollments (
                    id               INTEGER PRIMARY KEY AUTOINCREMENT,
                    student_id       TEXT NOT NULL,
                    course_code      TEXT NOT NULL,
                    semester         TEXT NOT NULL,
                    ca_score         REAL CHECK (ca_score BETWEEN 0 AND 30),
                    attendance_score REAL CHECK (attendance_score BETWEEN 0 AND 10),
                    exam_score       REAL CHECK (exam_score BETWEEN 0 AND 60),
                    status           TEXT CHECK (status IN ('I', 'I*', 'I#')),
                    UNIQUE (student_id, course_code, semester),
                    FOREIGN KEY (student_id)  REFERENCES students(student_id) ON DELETE CASCADE,
                    FOREIGN KEY (course_code) REFERENCES courses(code) ON DELETE CASCADE
                )
                """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS grade_scale (
                    letter         TEXT PRIMARY KEY,
                    min_score      REAL NOT NULL,
                    interpretation TEXT NOT NULL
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

            // UMaT grading scale (Students' Handbook, Section 16.1)
            st.execute("""
                INSERT OR IGNORE INTO grade_scale (letter, min_score, interpretation) VALUES
                    ('A', 80, 'Excellent'),
                    ('B', 70, 'Very Good'),
                    ('C', 60, 'Good'),
                    ('D', 50, 'Pass'),
                    ('F', 0, 'Fail')
                """);

        } catch (SQLException e) {
            throw new RuntimeException("Could not set up the database", e);
        }
    }
}