package rgs.model;

public class Course {
    private String code;
    private String title;
    private int creditHours;
    private int capacity;
    private int level;
    private int semester;

    public Course(String code, String title, int creditHours, int capacity, int level, int semester) {
        this.code = code;
        this.title = title;
        this.creditHours = creditHours;
        this.capacity = capacity;
        this.level = level;
        this.semester = semester;
    }

    // keeps older test code working: level 100, first semester
    public Course(String code, String title, int creditHours, int capacity) {
        this(code, title, creditHours, capacity, 100, 1);
    }

    public String getCode() { return code; }
    public String getTitle() { return title; }
    public int getCreditHours() { return creditHours; }
    public int getCapacity() { return capacity; }
    public int getLevel() { return level; }
    public int getSemester() { return semester; }

    public void setTitle(String title) { this.title = title; }
    public void setCreditHours(int creditHours) { this.creditHours = creditHours; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public void setLevel(int level) { this.level = level; }
    public void setSemester(int semester) { this.semester = semester; }

    @Override
    public String toString() {
        return code + " | " + title + " | " + creditHours + " credits | level " + level
                + " | semester " + semester;
    }
}