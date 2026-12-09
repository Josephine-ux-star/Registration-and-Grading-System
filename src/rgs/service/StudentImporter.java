package rgs.service;

import rgs.dao.StudentDao;
import rgs.model.ProgrammeCatalog;
import rgs.model.Student;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Imports students from a CSV file with the columns:
 * name, programme, level, email, index   (email and index may be left empty)
 */
public class StudentImporter {

    public record Result(int imported, List<String> problems) {}

    private final StudentDao dao = new StudentDao();
    private final IndexNumberGenerator generator = new IndexNumberGenerator();

    public Result importFile(File file) throws IOException {
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);

        Map<String, String> programmes = new HashMap<>();
        for (String faculty : ProgrammeCatalog.faculties()) {
            for (String programme : ProgrammeCatalog.programmesIn(faculty)) {
                programmes.put(programme.toLowerCase(), programme);
            }
        }

        int imported = 0;
        List<String> problems = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0) {
                line = line.replace("\uFEFF", ""); // hidden marker that Excel can add
            }
            if (line.isBlank()) {
                continue;
            }
            List<String> fields = splitCsv(line);
            if (i == 0 && field(fields, 0).equalsIgnoreCase("name")) {
                continue; // header row
            }

            int row = i + 1;
            String name = field(fields, 0).replaceAll("\\s+", " ");
            String programme = programmes.get(field(fields, 1).toLowerCase());
            String email = field(fields, 3);
            String index = field(fields, 4).toUpperCase();

            if (name.isEmpty()) {
                problems.add("Row " + row + ": the name is empty");
                continue;
            }
            if (programme == null) {
                problems.add("Row " + row + ": unknown programme \"" + field(fields, 1) + "\"");
                continue;
            }
            int level;
            try {
                level = Integer.parseInt(field(fields, 2));
            } catch (NumberFormatException e) {
                problems.add("Row " + row + ": the level must be 100, 200, 300 or 400");
                continue;
            }
            if (level < 100 || level > 400 || level % 100 != 0) {
                problems.add("Row " + row + ": the level must be 100, 200, 300 or 400");
                continue;
            }
            if (!email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                problems.add("Row " + row + ": the email address is not valid");
                continue;
            }

            try {
                // protects against importing the same file twice
                if (dao.existsSimilar(name, programme, level)) {
                    problems.add("Row " + row + ": " + name + " is already registered on " + programme
                            + " (level " + level + ")");
                    continue;
                }
                if (index.isEmpty()) {
                    String campus = field(fields, 5).toLowerCase();
                    boolean essikado = campus.isEmpty()
                            ? IndexNumberGenerator.SRID.equals(ProgrammeCatalog.facultyOf(programme))
                            : campus.contains("essikado") || campus.contains("sri");
                    index = generator.next(programme, level, essikado);
                } else if (!IndexNumberGenerator.FORMAT.matcher(index).matches()) {
                    problems.add("Row " + row + ": the index number must look like SRI.41.008.001.26");
                    continue;
                } else if (dao.findById(index) != null) {
                    problems.add("Row " + row + ": index number " + index + " already exists");
                    continue;
                }
                dao.add(new Student(index, name, programme, level,
                        email.isEmpty() ? null : email, ProgrammeCatalog.awardTypeOf(programme)));
                imported++;
            } catch (SQLException e) {
                problems.add("Row " + row + ": could not be saved (" + e.getMessage() + ")");
            }
        }
        return new Result(imported, problems);
    }

    private static String field(List<String> fields, int position) {
        return position < fields.size() ? fields.get(position) : "";
    }

    /** Splits one CSV line on commas, ignoring commas inside "quotes". */
    private static List<String> splitCsv(String line) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (char ch : line.toCharArray()) {
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) {
                parts.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        parts.add(current.toString().trim());
        return parts;
    }
}