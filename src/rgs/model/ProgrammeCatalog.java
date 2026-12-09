package rgs.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** UMaT faculties/schools and their programmes (Students' Handbook, Section 11). */
public class ProgrammeCatalog {

    private static final Map<String, List<String>> BY_FACULTY = new LinkedHashMap<>();

    static {
        BY_FACULTY.put("Faculty of Engineering (FoE)", List.of(
                "BSc Mechanical Engineering",
                "BSc Electrical and Electronic Engineering",
                "BSc Renewable Energy Engineering",
                "BSc Telecommunication Engineering",
                "Diploma in Plant and Maintenance Engineering",
                "Diploma in Electrical and Electronic Engineering",
                "Certificate in Plant and Maintenance Engineering",
                "Certificate in Electrical Technology",
                "Certificate in Bioenergy",
                "Certificate in Solar Photovoltaic and Solar Thermal Systems"));

        BY_FACULTY.put("Faculty of Integrated Management Sciences (FIMS)", List.of(
                "BSc Economics and Industrial Organisation",
                "BSc Logistics and Transport Management",
                "BSc Finance and Data Science",
                "Certificate in English",
                "Certificate in French",
                "Certificate in Small-Scale Mine and Quarry Administration"));

        BY_FACULTY.put("School of Petroleum Studies (SPetS)", List.of(
                "BSc Petroleum Engineering",
                "BSc Natural Gas Engineering",
                "BSc Petroleum Geosciences and Engineering",
                "BSc Petroleum Refining and Petrochemical Engineering",
                "BSc Chemical Engineering",
                "Certificate in Drilling Fluids Technology",
                "Certificate in Oil Well Cementing Technology",
                "Certificate in Natural Gas Technology",
                "Certificate in Reservoir Management",
                "Certificate in Chemical Technology"));

        BY_FACULTY.put("Faculty of Geosciences and Environmental Studies (FGES)", List.of(
                "BSc Geomatic Engineering",
                "BSc Geological Engineering",
                "BSc Environmental and Safety Engineering",
                "BSc Land Administration and Information System",
                "BSc Spatial Planning",
                "Diploma in General Drilling",
                "Certificate in Survey and Mapping",
                "Certificate in Water Resources",
                "Certificate in Geological Assistantship",
                "Certificate in Environmental Monitoring and Analysis",
                "Certificate in Occupational Health and Safety",
                "Certificate in Drone Operations and Applications"));

        BY_FACULTY.put("Faculty of Mining and Minerals Technology (FMMT)", List.of(
                "BSc Mining Engineering",
                "BSc Minerals Engineering",
                "Certificate in Minerals Technology",
                "Certificate in Surface and Underground Mining",
                "Certificate in Metal Smithing and Jewellery Technology"));

        BY_FACULTY.put("Faculty of Computing and Mathematical Sciences (FCaMS)", List.of(
                "BSc Mathematics",
                "BSc Computer Science and Engineering",
                "BSc Statistical Data Science",
                "BSc Cyber Security",
                "BSc Information Systems and Technology",
                "BSc Robotics Engineering and Artificial Intelligence",
                "Certificate in Information Systems and Technology",
                "Certificate in Applied Statistics",
                "Certificate in Cyber Security",
                "Certificate in Data Analytics and Machine Learning",
                "Certificate in Network and Systems Administration",
                "Certificate in Software Development"));

        // Essikado campus (Sekondi-Takoradi): the full list from Section 11.2 of the handbook.
        // Some of these programmes are also offered at Tarkwa under the faculties above.
        BY_FACULTY.put("School of Railways and Infrastructure Development (SRID)", List.of(
                "BSc Geomatic Engineering",
                "BSc Geological Engineering",
                "BSc Environmental and Safety Engineering",
                "BSc Mechanical Engineering",
                "BSc Electrical and Electronic Engineering",
                "BSc Computer Science and Engineering",
                "BSc Mathematics with Finance",
                "BSc Civil Engineering",
                "BSc Data Science and Analytics",
                "BSc Transport Planning and Management",
                "Diploma in Plant and Maintenance Engineering",
                "Diploma in Electrical and Electronic Engineering",
                "Certificate in Survey and Mapping",
                "Certificate in Occupational Health and Safety",
                "Certificate in Geological Assistantship",
                "Certificate in Geotechnical Technology",
                "Certificate in Railway Planning and Operations"));
    }

    public static List<String> faculties() {
        return new ArrayList<>(BY_FACULTY.keySet());
    }

    public static List<String> programmesIn(String faculty) {
        return BY_FACULTY.getOrDefault(faculty, List.of());
    }

    /** The first faculty that lists the programme (shared programmes belong to their Tarkwa faculty). */
    public static String facultyOf(String programme) {
        for (Map.Entry<String, List<String>> entry : BY_FACULTY.entrySet()) {
            if (entry.getValue().contains(programme)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** DEGREE, DIPLOMA or CERTIFICATE, decided by the programme name. */
    public static String awardTypeOf(String programme) {
        if (programme.startsWith("Diploma")) return "DIPLOMA";
        if (programme.startsWith("Certificate")) return "CERTIFICATE";
        return "DEGREE";
    }

    public static String awardLabel(String awardType) {
        return switch (awardType) {
            case "DIPLOMA" -> "Diploma";
            case "CERTIFICATE" -> "Certificate";
            default -> "Degree";
        };
    }
}