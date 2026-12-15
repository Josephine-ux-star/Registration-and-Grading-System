package rgs.service;

import rgs.dao.RegistrationDao;
import rgs.dao.RegistrationDao.Registration;
import rgs.model.Student;
import rgs.service.GradingService.CourseResult;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Works out a student's transcript, semester averages and CWA (Students' Handbook, Section 16). */
public class ResultsService {

    public record SemesterAverage(String semester, int credits, double average) {}

    public record Transcript(List<Registration> results, List<SemesterAverage> semesters,
                             int countedCredits, double weightedMarks, double cwa,
                             List<String> trailing, String classification, String standing) {}

    private final RegistrationDao registrations = new RegistrationDao();

    public Transcript transcriptFor(Student student) throws SQLException {
        List<Registration> results = new ArrayList<>(registrations.forStudent(student.getStudentId()));
        results.sort(Comparator.comparing(Registration::semester).thenComparing(Registration::courseCode));

        List<CourseResult> counted = new ArrayList<>();
        Map<String, List<CourseResult>> bySemester = new LinkedHashMap<>();
        Map<String, Registration> latest = new LinkedHashMap<>();

        for (Registration r : results) {
            latest.put(r.courseCode(), r); // a later attempt replaces an earlier one
            if (r.isGraded() && r.status() == null) {
                CourseResult result = new CourseResult(r.credits(), r.total());
                counted.add(result);
                bySemester.computeIfAbsent(r.semester(), key -> new ArrayList<>()).add(result);
            }
        }

        List<SemesterAverage> semesters = new ArrayList<>();
        for (Map.Entry<String, List<CourseResult>> entry : bySemester.entrySet()) {
            semesters.add(new SemesterAverage(entry.getKey(),
                    GradingService.totalCredits(entry.getValue()), GradingService.cwa(entry.getValue())));
        }

        List<String> trailing = new ArrayList<>();
        for (Registration r : latest.values()) {
            if (r.trailing()) {
                trailing.add(r.courseCode() + " (" + (r.status() != null ? r.status() : "F") + ")");
            }
        }

        int credits = GradingService.totalCredits(counted);
        double weighted = GradingService.weightedMarks(counted);
        double cwa = GradingService.cwa(counted);

        String classification;
        String standing;
        if (credits == 0) {
            classification = "Not yet available";
            standing = "Not yet available";
        } else {
            classification = "DEGREE".equals(student.getAwardType())
                    ? GradingService.degreeClass(cwa) : GradingService.diplomaClass(cwa);
            standing = GradingService.standing(cwa, student.getLevel());
        }
        return new Transcript(results, semesters, credits, weighted, cwa, trailing, classification, standing);
    }

    /** 24.0 shows as 24, 24.5 as 24.5, and a missing mark as a dash. */
    public static String mark(Double value) {
        if (value == null) {
            return "-";
        }
        return value % 1 == 0 ? String.valueOf(value.longValue()) : String.valueOf(value);
    }

    /** The letter grade, or the status (I, I*, I#), or a dash if the course is not fully graded yet. */
    public static String grade(Registration r) {
        if (r.status() != null) {
            return r.status();
        }
        return r.isGraded() ? GradingService.letter(r.total()) : "-";
    }
}