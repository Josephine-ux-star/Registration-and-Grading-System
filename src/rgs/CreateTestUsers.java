package rgs;

import rgs.dao.StudentDao;
import rgs.dao.UserDao;
import rgs.db.DatabaseManager;
import rgs.model.Student;
import rgs.service.PasswordHasher;

import java.sql.SQLException;
import java.util.List;

/** Testing only: creates a lecturer account and a student account. Delete this file before submitting. */
public class CreateTestUsers {

    public static void main(String[] args) throws Exception {
        DatabaseManager.initialize();
        UserDao users = new UserDao();

        create(users, "lecturer", "lecturer123", "LECTURER", null);

        List<Student> students = new StudentDao().findAll();
        if (students.isEmpty()) {
            System.out.println("Add or import a student first, then run this again.");
        } else {
            create(users, "student", "student123", "STUDENT", students.get(0).getStudentId());
            System.out.println("The student account is linked to: " + students.get(0).getName());
        }
    }

    private static void create(UserDao users, String username, String password, String role, String studentId) {
        try {
            users.add(username, PasswordHasher.hash(password), role, studentId);
            System.out.println("Created " + username + " / " + password);
        } catch (SQLException e) {
            System.out.println(username + " already exists");
        }
    }
}