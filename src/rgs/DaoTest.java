package rgs;

import rgs.dao.CourseDao;
import rgs.dao.StudentDao;
import rgs.db.DatabaseManager;
import rgs.model.Course;
import rgs.model.Student;

import java.sql.SQLException;

public class DaoTest {
    public static void main(String[] args) throws Exception {
        DatabaseManager.initialize();
        StudentDao students = new StudentDao();
        CourseDao courses = new CourseDao();

        // start clean so the test can be run again and again
        students.delete("S001");
        courses.delete("CE 201");

        students.add(new Student("S001", "Edith Amoah", "Environmental And Safety Engineering", 200, "edith@gmail.com"));
        courses.add(new Course("CE 201", "Thermodynamics", 3, 50));

        System.out.println("All students:");
        for (Student s : students.findAll()) {
            System.out.println(" - " + s);
        }

        System.out.println("All courses:");
        for (Course c : courses.findAll()) {
            System.out.println(" - " + c);
        }

        System.out.println("Search 'edith' finds: " + students.search("edith").size() + " student(s)");

        // the database should refuse a duplicate student ID
        try {
            students.add(new Student("S001", "Someone Else", "Civil Engineering", 100, null));
            System.out.println("PROBLEM: duplicate was accepted");
        } catch (SQLException e) {
            System.out.println("Duplicate correctly blocked by the database");
        }
    }
}