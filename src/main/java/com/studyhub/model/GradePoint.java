package com.studyhub.model;

import java.time.LocalDate;

/** One point on a course's grade trend: the running course grade after an assignment was graded. */
public record GradePoint(LocalDate date, String assignmentTitle, double assignmentPercent, double runningPercent) {}
