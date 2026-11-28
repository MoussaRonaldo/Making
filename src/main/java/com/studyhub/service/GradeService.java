package com.studyhub.service;

import com.studyhub.model.Assignment;
import com.studyhub.model.AssignmentStatus;
import com.studyhub.model.Course;
import com.studyhub.model.GradeCategory;
import com.studyhub.model.GradePoint;
import com.studyhub.model.GradeSummary;
import com.studyhub.model.GradingMode;
import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.GradeCategoryRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes course grades. Only GRADED work counts; completed-but-ungraded work is never treated as a
 * zero. Overdue unfinished work counts as zero only when the user enables "missing as zero".
 */
public class GradeService {
    private final AssignmentRepository assignments;
    private final GradeCategoryRepository categories;
    private final SettingsService settings;
    private final Clock clock;

    public GradeService(AssignmentRepository assignments, GradeCategoryRepository categories,
                        SettingsService settings, Clock clock) {
        this.assignments = assignments;
        this.categories = categories;
        this.settings = settings;
        this.clock = clock;
    }

    public GradeSummary summarize(Course course) {
        return summarize(course.getGradingMode(), assignments.findByCourse(course.getId()),
                categories.findByCourse(course.getId()), settings.isMissingAsZero(), LocalDateTime.now(clock));
    }

    public static GradeSummary summarize(GradingMode mode, List<Assignment> list, List<GradeCategory> cats,
                                         boolean missingAsZero, LocalDateTime now) {
        GradeSummary s = new GradeSummary();
        s.setMode(mode);
        List<Assignment> counted = new ArrayList<>();
        for (Assignment a : list) {
            switch (a.getStatus()) {
                case GRADED -> {
                    s.setGradedCount(s.getGradedCount() + 1);
                    counted.add(a);
                }
                case COMPLETED -> s.setUngradedCount(s.getUngradedCount() + 1);
                case NOT_COMPLETED -> {
                    s.setNotCompletedCount(s.getNotCompletedCount() + 1);
                    if (a.isOverdue(now)) {
                        s.setMissingCount(s.getMissingCount() + 1);
                        if (missingAsZero && a.getPointsPossible() != null && a.getPointsPossible() > 0) counted.add(a);
                    }
                }
            }
        }
        double earned = 0, possible = 0;
        for (Assignment a : counted) {
            earned += earnedOf(a);
            possible += possibleOf(a);
        }
        s.setPointsEarned(earned);
        s.setPointsPossible(possible);

        if (mode == GradingMode.WEIGHTED && !cats.isEmpty()) {
            Map<Long, double[]> byCat = new LinkedHashMap<>();
            Map<Long, Integer> counts = new LinkedHashMap<>();
            for (GradeCategory c : cats) {
                byCat.put(c.getId(), new double[2]);
                counts.put(c.getId(), 0);
            }
            int uncategorised = 0;
            for (Assignment a : counted) {
                double[] acc = a.getCategoryId() == null ? null : byCat.get(a.getCategoryId());
                if (acc == null) {
                    uncategorised++;
                    continue;
                }
                acc[0] += earnedOf(a);
                acc[1] += possibleOf(a);
                counts.merge(a.getCategoryId(), 1, Integer::sum);
            }
            double weighted = 0, weightUsed = 0, totalWeight = 0;
            for (GradeCategory c : cats) {
                double[] acc = byCat.get(c.getId());
                Double pct = acc[1] > 0 ? acc[0] / acc[1] * 100 : null;
                s.getCategories().add(new GradeSummary.CategoryGrade(c.getName(), c.getWeight(), pct, acc[0], acc[1], counts.get(c.getId())));
                totalWeight += c.getWeight();
                if (pct != null && c.getWeight() > 0) {
                    weighted += pct * c.getWeight();
                    weightUsed += c.getWeight();
                }
            }
            s.setPercent(weightUsed > 0 ? weighted / weightUsed : null);
            if (Math.abs(totalWeight - 100) > 0.01)
                s.getWarnings().add("Category weights add up to " + trim(totalWeight) + "% (not 100%). Grades are normalised.");
            if (uncategorised > 0)
                s.getWarnings().add(uncategorised + " graded item" + (uncategorised == 1 ? " has" : "s have") + " no category and "
                        + (uncategorised == 1 ? "is" : "are") + " excluded from the weighted grade.");
        } else {
            if (mode == GradingMode.WEIGHTED)
                s.getWarnings().add("Weighted grading is on but no categories are defined; using total points.");
            s.setPercent(possible > 0 ? earned / possible * 100 : null);
        }
        return s;
    }

    /** Running course grade after each graded assignment, in chronological order. */
    public List<GradePoint> trend(Course course) {
        List<Assignment> all = assignments.findByCourse(course.getId());
        List<GradeCategory> cats = categories.findByCourse(course.getId());
        List<Assignment> graded = all.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.GRADED)
                .sorted(Comparator.comparing(GradeService::gradeDate))
                .toList();
        List<GradePoint> points = new ArrayList<>();
        List<Assignment> prefix = new ArrayList<>();
        for (Assignment a : graded) {
            prefix.add(a);
            GradeSummary s = summarize(course.getGradingMode(), prefix, cats, false, LocalDateTime.MIN);
            if (s.getPercent() == null) continue;
            Double own = a.getPercent();
            points.add(new GradePoint(gradeDate(a), a.getTitle(), own == null ? s.getPercent() : own, s.getPercent()));
        }
        return points;
    }

    private static LocalDate gradeDate(Assignment a) {
        if (a.getDueDate() != null) return a.getDueDate();
        if (a.getGradedAt() != null) return a.getGradedAt().toLocalDate();
        return a.getCreatedAt() == null ? LocalDate.MIN : a.getCreatedAt().toLocalDate();
    }

    private static double earnedOf(Assignment a) {
        return a.getStatus() == AssignmentStatus.GRADED && a.getPointsEarned() != null ? a.getPointsEarned() : 0;
    }

    private static double possibleOf(Assignment a) {
        return a.getPointsPossible() == null ? 0 : a.getPointsPossible();
    }

    private static String trim(double d) {
        return d % 1 == 0 ? String.valueOf((long) d) : String.format("%.1f", d);
    }
}
