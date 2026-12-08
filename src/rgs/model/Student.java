package rgs.model;

public class Student {
    private String studentId;
    private String name;
    private String program;
    private int level;
    private String email;
    private String awardType;

    public Student(String studentId, String name, String program, int level,
                   String email, String awardType) {
        this.studentId = studentId;
        this.name = name;
        this.program = program;
        this.level = level;
        this.email = email;
        this.awardType = awardType;
    }

    // keeps DaoTest working: defaults to a degree student
    public Student(String studentId, String name, String program, int level, String email) {
        this(studentId, name, program, level, email, "DEGREE");
    }

    public String getStudentId() { return studentId; }
    public String getName() { return name; }
    public String getProgram() { return program; }
    public int getLevel() { return level; }
    public String getEmail() { return email; }
    public String getAwardType() { return awardType; }

    public void setName(String name) { this.name = name; }
    public void setProgram(String program) { this.program = program; }
    public void setLevel(int level) { this.level = level; }
    public void setEmail(String email) { this.email = email; }
    public void setAwardType(String awardType) { this.awardType = awardType; }

    @Override
    public String toString() {
        return studentId + " | " + name + " | " + program + " | Level " + level;
    }
}