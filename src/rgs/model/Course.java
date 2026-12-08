package rgs.model;

public class Course {
    private String code;
    private String title;
    private int creditHours;
    private int capacity;

    public Course(String code, String title, int creditHours, int capacity) {
        this.code = code;
        this.title = title;
        this.creditHours = creditHours;
        this.capacity = capacity;
    }

    public String getCode() { return code; }
    public String getTitle() { return title; }
    public int getCreditHours() { return creditHours; }
    public int getCapacity() { return capacity; }

    public void setTitle(String title) { this.title = title; }
    public void setCreditHours(int creditHours) { this.creditHours = creditHours; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    @Override
    public String toString() {
        return code + " | " + title + " | " + creditHours + " credits | capacity " + capacity;
    }
}