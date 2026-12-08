package rgs.model;

public class Student {
    private String studentId;
    private String name;
    private String program;
    private int level;
    private String email;

    public Student(String studentId, String name, String program, int level, String email) {
        this.studentId = studentId;
        this.name = name;
        this.program = program;
        this.level = level;
        this.email = email;
    }

    public String getStudentId() { return studentId; }
    public String getName() { return name; }
    public String getProgram() { return program; }
    public int getLevel() { return level; }
    public String getEmail() { return email; }

    public void setName(String name) { this.name = name; }
    public void setProgram(String program) { this.program = program; }
    public void setLevel(int level) { this.level = level; }
    public void setEmail(String email) { this.email = email; }

    @Override
    public String toString() {
        return studentId + " | " + name + " | " + program + " | Level " + level;
    }
}