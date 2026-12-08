package rgs.service;

import java.util.List;

/**
 * UMaT grading rules, taken from the Students' Handbook (Section 16 and 15.8-15.12).
 */
public class GradingService {

    /** One course result: its credit hours and the total mark out of 100. */
    public record CourseResult(int credits, double mark) {}

    public static final double MAX_CA = 30;
    public static final double MAX_ATTENDANCE = 10;
    public static final double MAX_EXAM = 60;

    // ---------- Marks and letter grades ----------

    public static double total(double ca, double attendance, double exam) {
        return ca + attendance + exam;
    }

    public static String letter(double mark) {
        if (mark >= 80) return "A";
        if (mark >= 70) return "B";
        if (mark >= 60) return "C";
        if (mark >= 50) return "D";
        return "F";
    }

    public static String interpretation(String letter) {
        return switch (letter) {
            case "A" -> "Excellent";
            case "B" -> "Very Good";
            case "C" -> "Good";
            case "D" -> "Pass";
            default -> "Fail";
        };
    }

    // ---------- Cumulative Weighted Average (CWA) ----------

    public static double weightedMarks(List<CourseResult> results) {
        double sum = 0;
        for (CourseResult r : results) {
            sum += r.credits() * r.mark();
        }
        return sum;
    }

    public static int totalCredits(List<CourseResult> results) {
        int sum = 0;
        for (CourseResult r : results) {
            sum += r.credits();
        }
        return sum;
    }

    /** CWA = cumulative weighted marks / cumulative credits, rounded to 2 decimals. */
    public static double cwa(List<CourseResult> results) {
        int credits = totalCredits(results);
        if (credits == 0) {
            return 0;
        }
        return round2(weightedMarks(results) / credits);
    }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    // ---------- Classification ----------

    public static String degreeClass(double cwa) {
        if (cwa >= 80) return "First Class";
        if (cwa >= 70) return "Second Class (Upper Division)";
        if (cwa >= 60) return "Second Class (Lower Division)";
        if (cwa >= 50) return "Pass";
        return "Fail";
    }

    public static String diplomaClass(double cwa) {
        if (cwa >= 80) return "Distinction";
        if (cwa >= 50) return "Pass";
        return "Fail";
    }

    /**
     * Advisory academic standing from the CWA at the end of the second semester.
     * The official decision is always made by the Faculty/School Board.
     */
    public static String standing(double cwa, int level) {
        int year = level / 100;
        if (year >= 4) {
            return cwa < 50 ? "Below graduation requirement (grace period applies)" : "Good standing";
        }
        if (cwa < 45) {
            return year == 1 ? "Withdrawal, with option to repeat as fee-paying" : "Repeat the year";
        }
        if (cwa < 50) {
            return "Probation";
        }
        return "Good standing";
    }

    // ---------- What-if predictors ----------

    /** Exam mark (out of 60) needed to reach a target total. Null if it cannot be reached. */
    public static Double requiredExamScore(double ca, double attendance, double targetMark) {
        double needed = targetMark - ca - attendance;
        if (needed > MAX_EXAM) {
            return null;
        }
        return round2(Math.max(needed, 0));
    }

    /** Average mark needed in the coming semester to reach a target CWA. Null if impossible. */
    public static Double requiredSemesterAverage(double currentWeightedMarks, int currentCredits,
                                                 int newCredits, double targetCwa) {
        if (newCredits <= 0) {
            return null;
        }
        double needed = (targetCwa * (currentCredits + newCredits) - currentWeightedMarks) / newCredits;
        if (needed > 100) {
            return null;
        }
        return round2(Math.max(needed, 0));
    }
}