package com.studyhub.service;

import com.studyhub.model.Course;
import com.studyhub.model.GradeCategory;
import com.studyhub.model.GradingMode;
import com.studyhub.repository.AssignmentRepository;
import com.studyhub.repository.CourseRepository;
import com.studyhub.repository.Database;
import com.studyhub.repository.GradeCategoryRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class CourseService {
    public static final List<String> PALETTE = List.of(
            "#4f6bed", "#e5484d", "#30a46c", "#f76b15", "#8e4ec6", "#12a594", "#d6409f", "#ffb224", "#0091ff", "#6e56cf");

    private final Database db;
    private final CourseRepository courses;
    private final GradeCategoryRepository categories;
    private final AssignmentRepository assignments;
    private final DataBus bus;

    public CourseService(Database db, CourseRepository courses, GradeCategoryRepository categories,
                         AssignmentRepository assignments, DataBus bus) {
        this.db = db;
        this.courses = courses;
        this.categories = categories;
        this.assignments = assignments;
        this.bus = bus;
    }

    public List<Course> list() { return courses.findAll(); }

    public Optional<Course> get(long id) { return courses.findById(id); }

    public Map<Long, Course> byId() {
        return list().stream().collect(Collectors.toMap(Course::getId, Function.identity()));
    }

    public Course save(Course c) {
        if (c.getName() == null || c.getName().isBlank()) throw new ValidationException("Class name is required.");
        c.setName(c.getName().trim());
        if (c.getName().length() > 120) throw new ValidationException("Class name is too long (max 120 characters).");
        courses.findByName(c.getName()).ifPresent(existing -> {
            if (!existing.getId().equals(c.getId()))
                throw new ValidationException("A class named \"" + c.getName() + "\" already exists.");
        });
        if (c.getColor() == null || !c.getColor().matches("#[0-9a-fA-F]{6}")) {
            c.setColor(PALETTE.get((int) (list().size() % PALETTE.size())));
        }
        courses.save(c);
        bus.publish(DataBus.Topic.COURSES);
        return c;
    }

    public void delete(long id) {
        courses.delete(id);
        bus.publish(DataBus.Topic.ALL);
    }

    public int assignmentCount(long courseId) { return assignments.countByCourse(courseId); }

    public String nextColor() { return PALETTE.get(list().size() % PALETTE.size()); }

    // ---- weighted categories ----

    public List<GradeCategory> categories(long courseId) { return categories.findByCourse(courseId); }

    /**
     * Replaces a course's categories with the given list (matching by id). Categories missing from the
     * list are deleted; their assignments become uncategorised (ON DELETE SET NULL).
     */
    public void saveCategories(long courseId, GradingMode mode, List<GradeCategory> updated) {
        Course course = courses.findById(courseId).orElseThrow(() -> new ValidationException("Class not found."));
        Set<String> names = new HashSet<>();
        for (GradeCategory g : updated) {
            if (g.getName() == null || g.getName().isBlank()) throw new ValidationException("Every category needs a name.");
            if (g.getWeight() < 0 || g.getWeight() > 100) throw new ValidationException("Category weights must be between 0 and 100.");
            if (!names.add(g.getName().trim().toLowerCase())) throw new ValidationException("Duplicate category \"" + g.getName() + "\".");
        }
        db.inTransaction(() -> {
            Set<Long> keep = new HashSet<>();
            for (GradeCategory g : updated) {
                g.setCourseId(courseId);
                g.setName(g.getName().trim());
                categories.save(g);
                keep.add(g.getId());
            }
            for (GradeCategory existing : categories.findByCourse(courseId)) {
                if (!keep.contains(existing.getId())) categories.delete(existing.getId());
            }
            course.setGradingMode(mode);
            courses.save(course);
        });
        bus.publish(DataBus.Topic.COURSES);
    }
}
