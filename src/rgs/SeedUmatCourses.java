package rgs;

import rgs.dao.CourseDao;
import rgs.db.DatabaseManager;
import rgs.model.Course;

import java.sql.SQLException;

/**
 * Adds (or corrects) the real Level 200, first-semester courses of BSc Computer Science and Engineering.
 * If a course already exists, its title, credit hours, level, semester and programme are corrected.
 */
public class SeedUmatCourses {

    private static final String PROGRAMME = "BSc Computer Science and Engineering";
    private static final int LEVEL = 200;
    private static final int SEMESTER = 1;
    private static final int CAPACITY = 100;

    public static void main(String[] args) throws Exception {
        DatabaseManager.initialize();
        CourseDao dao = new CourseDao();

        // code, title, credit hours
        save(dao, "CE 251", "General Psychology", 3);
        save(dao, "CE 265", "Differential Equations", 3);
        save(dao, "CE 271", "Computer Architecture and Organisation", 3);
        save(dao, "CE 273", "Computer Graphics", 2);
        save(dao, "CE 275", "Discrete Mathematics", 2);
        save(dao, "CE 277", "Programming with Java", 2);
        save(dao, "CE 279", "Advanced Database System", 2);
        save(dao, "CE 281", "Digital Systems and Design", 3);
    }

    private static void save(CourseDao dao, String code, String title, int credits) throws SQLException {
        Course course = new Course(code, title, credits, CAPACITY, LEVEL, SEMESTER, PROGRAMME);
        if (dao.findByCode(code) == null) {
            dao.add(course);
            System.out.println("Added   " + course);
        } else {
            dao.update(course);
            System.out.println("Updated " + course);
        }
    }
}