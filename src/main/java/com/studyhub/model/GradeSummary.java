package com.studyhub.model;

import java.util.ArrayList;
import java.util.List;

/** Computed grade information for a course. {@code percent} is null when nothing is graded yet. */
public class GradeSummary {
    private Double percent;
    private double pointsEarned;
    private double pointsPossible;
    private int gradedCount;
    private int ungradedCount;
    private int missingCount;
    private int notCompletedCount;
    private GradingMode mode = GradingMode.POINTS;
    private final List<CategoryGrade> categories = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    public record CategoryGrade(String name, double weight, Double percent, double earned, double possible, int count) {}

    public String getLetter() { return letterFor(percent); }

    public static String letterFor(Double p) {
        if (p == null) return "—";
        if (p >= 97) return "A+";
        if (p >= 93) return "A";
        if (p >= 90) return "A-";
        if (p >= 87) return "B+";
        if (p >= 83) return "B";
        if (p >= 80) return "B-";
        if (p >= 77) return "C+";
        if (p >= 73) return "C";
        if (p >= 70) return "C-";
        if (p >= 67) return "D+";
        if (p >= 63) return "D";
        if (p >= 60) return "D-";
        return "F";
    }

    public Double getPercent() { return percent; }
    public void setPercent(Double percent) { this.percent = percent; }
    public double getPointsEarned() { return pointsEarned; }
    public void setPointsEarned(double pointsEarned) { this.pointsEarned = pointsEarned; }
    public double getPointsPossible() { return pointsPossible; }
    public void setPointsPossible(double pointsPossible) { this.pointsPossible = pointsPossible; }
    public int getGradedCount() { return gradedCount; }
    public void setGradedCount(int gradedCount) { this.gradedCount = gradedCount; }
    public int getUngradedCount() { return ungradedCount; }
    public void setUngradedCount(int ungradedCount) { this.ungradedCount = ungradedCount; }
    public int getMissingCount() { return missingCount; }
    public void setMissingCount(int missingCount) { this.missingCount = missingCount; }
    public int getNotCompletedCount() { return notCompletedCount; }
    public void setNotCompletedCount(int notCompletedCount) { this.notCompletedCount = notCompletedCount; }
    public GradingMode getMode() { return mode; }
    public void setMode(GradingMode mode) { this.mode = mode; }
    public List<CategoryGrade> getCategories() { return categories; }
    public List<String> getWarnings() { return warnings; }
}
