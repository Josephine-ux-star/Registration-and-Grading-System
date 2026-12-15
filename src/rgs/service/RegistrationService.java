package rgs.service;

import rgs.dao.CourseDao;
import rgs.dao.RegistrationDao;
import rgs.dao.RegistrationDao.Registration;
import rgs.model.Course;
import rgs.model.ProgrammeCatalog;
import rgs.model.Student;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** UMaT registration rules (Students' Handbook, Sections 13.1, 15.7 and 16.4). */
public class RegistrationService {

    public static final int MIN_CREDITS = 15;
    public static final int MAX_WITH_TRAILED = 24;

    /** A course that can be registered now. "trailed" means the student failed or did not complete it before. */
    public record Offer(Course course, boolean trailed) {}

    private final CourseDao courses = new CourseDao();
    private final RegistrationDao registrations = new RegistrationDao();

    public static int minCredits(String awardType) {
        return MIN_CREDITS;
    }

    /** Degree 15-21, diploma 15-19, certificate 15-17 credit hours per semester. */
    public static int maxCredits(String awardType) {
        return switch (awardType) {
            case "DIPLOMA" -> 19;
            case "CERTIFICATE" -> 17;
            default -> 21;
        };
    }

    public static int totalCredits(List<Registration> list) {
        int total = 0;
        for (Registration r : list) {
            total += r.credits();
        }
        return total;
    }

    /** The courses a student can register in a semester: this semester's courses plus trailed ones. */
    public List<Offer> offersFor(Student student, int semesterNumber, String semesterLabel) throws SQLException {
        List<Registration> history = registrations.forStudent(student.getStudentId()); // newest first

        Set<String> registeredNow = new HashSet<>();
        Map<String, Registration> latest = new HashMap<>();
        for (Registration r : history) {
            if (r.semester().equals(semesterLabel)) {
                registeredNow.add(r.courseCode());
            }
            latest.putIfAbsent(r.courseCode(), r);
        }
        Set<String> passed = passedCodes(history);

        List<Offer> offers = new ArrayList<>();
        for (Course course : courses.findAll()) {
            if (registeredNow.contains(course.getCode()) || passed.contains(course.getCode())
                    || !offeredTo(course, student)) {
                continue;
            }
            Registration last = latest.get(course.getCode());
            if (last != null && last.trailing()) {
                offers.add(new Offer(course, true));
            } else if (last == null && course.getLevel() == student.getLevel()
                    && course.getSemester() == semesterNumber) {
                offers.add(new Offer(course, false));
            }
        }
        return offers;
    }

    /** The reason a course cannot be registered, or null if everything is fine. */
    public String problemWith(Student student, Course course, String semesterLabel, boolean trailed)
            throws SQLException {
        List<Registration> history = registrations.forStudent(student.getStudentId());

        int creditsNow = 0;
        for (Registration r : history) {
            if (r.semester().equals(semesterLabel)) {
                if (r.courseCode().equals(course.getCode())) {
                    return "Already registered for " + course.getCode() + " in this semester.";
                }
                creditsNow += r.credits();
            }
        }

        if (!offeredTo(course, student)) {
            return course.getCode() + " is not offered to " + student.getProgram() + ".";
        }

        int taken = registrations.countForCourse(course.getCode(), semesterLabel);
        if (taken >= course.getCapacity()) {
            return course.getCode() + " is full (" + taken + " of " + course.getCapacity() + " seats taken).";
        }

        Set<String> passed = passedCodes(history);
        for (String prerequisite : courses.prerequisitesOf(course.getCode())) {
            if (!passed.contains(prerequisite)) {
                return course.getCode() + " needs " + prerequisite + ", which has not been passed yet.";
            }
        }

        int limit = trailed ? MAX_WITH_TRAILED : maxCredits(student.getAwardType());
        int newTotal = creditsNow + course.getCreditHours();
        if (newTotal > limit) {
            return "This would bring the total to " + newTotal + " credit hours, but the limit is " + limit
                    + (trailed
                    ? " when adding trailed courses (Handbook 16.4)."
                    : " for " + ProgrammeCatalog.awardLabel(student.getAwardType()).toLowerCase()
                    + " students (Handbook 13.1).");
        }
        return null;
    }

    private static boolean offeredTo(Course course, Student student) {
        return course.getProgramme() == null || course.getProgramme().equals(student.getProgram());
    }

    private static Set<String> passedCodes(List<Registration> history) {
        Set<String> passed = new HashSet<>();
        for (Registration r : history) {
            if (r.passed()) {
                passed.add(r.courseCode());
            }
        }
        return passed;
    }
}