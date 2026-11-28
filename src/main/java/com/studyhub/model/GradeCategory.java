package com.studyhub.model;

import java.util.Objects;

/** A weighted grading bucket within a course (e.g. "Tests 40%"). Used when the course is WEIGHTED. */
public class GradeCategory {
    private Long id;
    private Long courseId;
    private String name;
    private double weight;

    public GradeCategory() {}

    public GradeCategory(Long courseId, String name, double weight) {
        this.courseId = courseId;
        this.name = name;
        this.weight = weight;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCourseId() { return courseId; }
    public void setCourseId(Long courseId) { this.courseId = courseId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }

    @Override public boolean equals(Object o) {
        return o instanceof GradeCategory c && id != null && Objects.equals(id, c.id);
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() { return name + " (" + (weight % 1 == 0 ? String.valueOf((int) weight) : String.valueOf(weight)) + "%)"; }
}
