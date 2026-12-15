package rgs;

import rgs.dao.StudentDao;
import rgs.dao.UserDao;
import rgs.db.DatabaseManager;
import rgs.model.Student;
import rgs.service.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/** Testing only: creates a lecturer account and a student account. Delete this file before submitting. */
public class CreateTestUsers {

    public static void main(String[] args) throws Exception {
        DatabaseManager.initialize();
        UserDao users = new UserDao();

        // start again so the student account can be linked to a different student
        try (Connection c = DatabaseManager.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM users WHERE username IN ('lecturer', 'student')")) {
            ps.executeUpdate();
        }

        create(users, "lecturer", "lecturer123", "LECTURER", null);

        // link the student account to a Computer Science and Engineering student if there is one
        List<Student> students = new StudentDao().findAll();
        Student chosen = null;
        for (Student s : students) {
            if (s.getProgram().equals("BSc Computer Science and Engineering")) {
                chosen = s;
                break;
            }
        }
        if (chosen == null && !students.isEmpty()) {
            chosen = students.get(0);
        }

        if (chosen == null) {
            System.out.println("Add a student first, then run this again.");
        } else {
            create(users, "student", "student123", "STUDENT", chosen.getStudentId());
            System.out.println("The student account is linked to: " + chosen.getName());
        }
    }

    private static void create(UserDao users, String username, String password, String role, String studentId) {
        try {
            users.add(username, PasswordHasher.hash(password), role, studentId);
            System.out.println("Created " + username + " / " + password);
        } catch (SQLException e) {
            System.out.println("Could not create " + username + ": " + e.getMessage());
        }
    }
}