package com.studyhub.service;

import com.studyhub.model.Event;
import com.studyhub.repository.EventRepository;
import com.studyhub.repository.ExtracurricularRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class EventService {
    private final EventRepository repo;
    private final ExtracurricularRepository activities;
    private final DataBus bus;

    public EventService(EventRepository repo, ExtracurricularRepository activities, DataBus bus) {
        this.repo = repo;
        this.activities = activities;
        this.bus = bus;
    }

    public List<Event> list() { return repo.findAll(); }

    public List<Event> byActivity(long activityId) { return repo.findByActivity(activityId); }

    public Optional<Event> get(long id) { return repo.findById(id); }

    public Event save(Event e) {
        if (e.getTitle() == null || e.getTitle().isBlank()) throw new ValidationException("Event title is required.");
        e.setTitle(e.getTitle().trim());
        if (e.getDate() == null) throw new ValidationException("Event date is required.");
        if (e.getStartTime() != null && e.getEndTime() != null && e.getEndTime().isBefore(e.getStartTime()))
            throw new ValidationException("End time must be after the start time.");
        if (e.getEndTime() != null && e.getStartTime() == null)
            throw new ValidationException("Set a start time before setting an end time.");
        if (e.getActivityId() != null && activities.findById(e.getActivityId()).isEmpty())
            throw new ValidationException("The selected activity no longer exists.");
        if (repo.existsDuplicate(e))
            throw new ValidationException("An identical event \"" + e.getTitle() + "\" already exists on that date.");
        repo.save(e);
        bus.publish(DataBus.Topic.EVENTS);
        return e;
    }

    public Event reschedule(long id, LocalDate date) {
        Event e = repo.findById(id).orElseThrow(() -> new ValidationException("Event no longer exists."));
        e.setDate(date);
        return save(e);
    }

    public void delete(long id) {
        repo.delete(id);
        bus.publish(DataBus.Topic.EVENTS);
    }
}
