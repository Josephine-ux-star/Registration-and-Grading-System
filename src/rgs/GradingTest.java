package rgs;

import rgs.service.GradingService;
import rgs.service.GradingService.CourseResult;

import java.util.ArrayList;
import java.util.List;

public class GradingTest {

    private static String show(Double value) {
        return value == null ? "not reachable" : String.valueOf(value);
    }

    public static void main(String[] args) {
        // Worked example from the UMaT Students' Handbook, Section 16.3
        List<CourseResult> sem1 = List.of(
                new CourseResult(3, 85), new CourseResult(3, 90), new CourseResult(2, 80),
                new CourseResult(3, 48), new CourseResult(3, 45), new CourseResult(3, 49));
        List<CourseResult> sem2 = List.of(
                new CourseResult(3, 75), new CourseResult(3, 54), new CourseResult(3, 67),
                new CourseResult(3, 36), new CourseResult(3, 70), new CourseResult(3, 80));

        System.out.println("Semester 1 average: " + GradingService.cwa(sem1) + " (handbook says 65.35)");
        System.out.println("Semester 2 average: " + GradingService.cwa(sem2) + " (handbook says 63.67)");

        List<CourseResult> both = new ArrayList<>(sem1);
        both.addAll(sem2);
        double cwa = GradingService.cwa(both);
        System.out.println("CWA after 2 semesters: " + cwa + " (handbook says 64.49)");
        System.out.println("Degree class: " + GradingService.degreeClass(cwa));

        System.out.println("Letters: 85=" + GradingService.letter(85)
                + ", 79.5=" + GradingService.letter(79.5)
                + ", 65=" + GradingService.letter(65)
                + ", 50=" + GradingService.letter(50)
                + ", 49.9=" + GradingService.letter(49.9));

        System.out.println("Exam mark needed for 70 with CA 24 + attendance 8: "
                + show(GradingService.requiredExamScore(24, 8, 70)));
        System.out.println("Exam mark needed for 80 with CA 10 + attendance 5: "
                + show(GradingService.requiredExamScore(10, 5, 80)));

        double weighted = GradingService.weightedMarks(both);
        int credits = GradingService.totalCredits(both);
        System.out.println("Average needed next semester (20 credits) to reach CWA 70: "
                + show(GradingService.requiredSemesterAverage(weighted, credits, 20, 70)));

        System.out.println("Standing at CWA 47 in year 2: " + GradingService.standing(47, 200));
    }
}