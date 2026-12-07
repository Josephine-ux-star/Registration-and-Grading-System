package rgs.model;

public class Student {
    private String studentId;
    private String name;
    private String program;
    private int level;

    public Student(String studentId, String name, String program, int level) {
        this.studentId = studentId;
        this.name = name;
        this.program = program;
        this.level = level;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return studentId + " | " + name + " | " + program + " | Level " + level;
    }
}