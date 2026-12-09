package rgs.service;

import rgs.dao.StudentDao;
import rgs.model.ProgrammeCatalog;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * UMaT-style index numbers, for example SRI.41.003.114.25
 *
 *   SRI      .  41         .  003     .  114       .  25
 *   campus/     programme     group      student      admission
 *   faculty     code          code       number       year
 */
public class IndexNumberGenerator {

    public static final String SRID = "School of Railways and Infrastructure Development (SRID)";
    public static final String ESSIKADO_CODE = "SRI";

    // EDIT HERE: the third part of a number (003, 010...). Newly generated numbers use this default.
    public static final String GROUP = "001";

    public static final Pattern FORMAT = Pattern.compile("^[A-Z]{2,5}\\.\\d{2}\\.\\d{3}\\.\\d{3}\\.\\d{2}$");

    // EDIT HERE: the prefix for each faculty/school at the Tarkwa campus
    private static final Map<String, String> FACULTY_CODES = Map.of(
            "Faculty of Engineering (FoE)", "FOE",
            "Faculty of Integrated Management Sciences (FIMS)", "FIMS",
            "School of Petroleum Studies (SPetS)", "SPETS",
            "Faculty of Geosciences and Environmental Studies (FGES)", "FGES",
            "Faculty of Mining and Minerals Technology (FMMT)", "FMMT",
            "Faculty of Computing and Mathematical Sciences (FCaMS)", "FCAMS",
            SRID, ESSIKADO_CODE);

    // EDIT HERE: real programme codes. Add one line per programme once you know its code.
    private static final Map<String, Integer> REAL_PROGRAMME_CODES = new HashMap<>();

    static {
        // REAL_PROGRAMME_CODES.put("BSc Computer Science and Engineering", 41);
    }

    private final StudentDao dao = new StudentDao();

    /** Next index number; the campus is Essikado when the programme belongs to the SRID school. */
    public String next(String programme, int level) throws SQLException {
        return next(programme, level, SRID.equals(ProgrammeCatalog.facultyOf(programme)));
    }

    public String next(String programme, int level, boolean essikadoCampus) throws SQLException {
        String faculty = ProgrammeCatalog.facultyOf(programme);
        String campusCode;
        if (essikadoCampus) {
            campusCode = ESSIKADO_CODE;
        } else {
            campusCode = faculty == null ? "UMT" : FACULTY_CODES.getOrDefault(faculty, "UMT");
        }

        String year = String.format("%02d", admissionYear(level) % 100);
        String prefix = String.format("%s.%02d.", campusCode, programmeNumber(programme));
        String suffix = "." + year;

        // the student number (4th part) continues after the highest one used for this programme and year
        int highest = 0;
        for (String id : dao.idsStartingWith(prefix)) {
            if (FORMAT.matcher(id).matches() && id.endsWith(suffix)) {
                int number = Integer.parseInt(id.split("\\.")[3]);
                highest = Math.max(highest, number);
            }
        }
        return prefix + GROUP + "." + String.format("%03d", highest + 1) + suffix;
    }

    /** The programme's real code if it is listed above, otherwise a placeholder that does not clash. */
    private static int programmeNumber(String programme) {
        Integer real = REAL_PROGRAMME_CODES.get(programme);
        if (real != null) {
            return real;
        }
        int number = 11;
        for (String faculty : ProgrammeCatalog.faculties()) {
            for (String p : ProgrammeCatalog.programmesIn(faculty)) {
                if (REAL_PROGRAMME_CODES.containsKey(p)) {
                    continue;
                }
                while (REAL_PROGRAMME_CODES.containsValue(number)) {
                    number++;
                }
                if (p.equals(programme)) {
                    return number;
                }
                number++;
            }
        }
        return 99;
    }

    /** The year a student of this level was admitted (the academic year starts in August). */
    public static int admissionYear(int level) {
        LocalDate today = LocalDate.now();
        int academicYearStart = today.getMonthValue() >= 8 ? today.getYear() : today.getYear() - 1;
        return academicYearStart - (level / 100 - 1);
    }

    /** SRI.41.003.114.25 becomes SRI.**.***.***.25 for people who may not see the full number. */
    public static String mask(String id) {
        if (id != null && FORMAT.matcher(id).matches()) {
            String[] parts = id.split("\\.");
            return parts[0] + ".**.***.***." + parts[4];
        }
        return "**********";
    }
}