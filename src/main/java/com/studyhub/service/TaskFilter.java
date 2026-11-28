package com.studyhub.service;

import com.studyhub.model.Priority;

/** Filtering/sorting options for the Tasks page. Null fields mean "any". */
public class TaskFilter {
    public enum Status { ALL, ACTIVE, COMPLETED, OVERDUE, TODAY, THIS_WEEK, NO_DATE }
    public enum Category { ALL, PERSONAL, SCHOOL, EXTRACURRICULAR, PROJECTS }
    public enum Sort { DUE_DATE, PRIORITY, TITLE, CREATED, STATUS }

    public Status status = Status.ACTIVE;
    public Category category = Category.ALL;
    public Priority priority;
    public Long activityId;
    public String text;
    public Sort sort = Sort.DUE_DATE;

    public TaskFilter status(Status s) { status = s; return this; }
    public TaskFilter category(Category c) { category = c; return this; }
    public TaskFilter priority(Priority p) { priority = p; return this; }
    public TaskFilter activity(Long id) { activityId = id; return this; }
    public TaskFilter text(String t) { text = t; return this; }
    public TaskFilter sort(Sort s) { sort = s; return this; }
}
