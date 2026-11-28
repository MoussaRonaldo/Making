package com.studyhub.service;

import com.studyhub.model.Extracurricular;
import com.studyhub.repository.EventRepository;
import com.studyhub.repository.ExtracurricularRepository;
import com.studyhub.repository.TaskRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ExtracurricularService {
    public static final List<String> PALETTE = List.of(
            "#8e4ec6", "#f76b15", "#12a594", "#d6409f", "#0091ff", "#30a46c", "#e5484d", "#ffb224");

    private final ExtracurricularRepository repo;
    private final EventRepository events;
    private final TaskRepository tasks;
    private final DataBus bus;

    public ExtracurricularService(ExtracurricularRepository repo, EventRepository events, TaskRepository tasks, DataBus bus) {
        this.repo = repo;
        this.events = events;
        this.tasks = tasks;
        this.bus = bus;
    }

    public List<Extracurricular> list() { return repo.findAll(); }

    public Optional<Extracurricular> get(long id) { return repo.findById(id); }

    public Map<Long, Extracurricular> byId() {
        return list().stream().collect(Collectors.toMap(Extracurricular::getId, Function.identity()));
    }

    public Extracurricular save(Extracurricular e) {
        if (e.getName() == null || e.getName().isBlank()) throw new ValidationException("Activity name is required.");
        e.setName(e.getName().trim());
        repo.findByName(e.getName()).ifPresent(existing -> {
            if (!existing.getId().equals(e.getId()))
                throw new ValidationException("An activity named \"" + e.getName() + "\" already exists.");
        });
        if (e.getColor() == null || !e.getColor().matches("#[0-9a-fA-F]{6}")) e.setColor(nextColor());
        repo.save(e);
        bus.publish(DataBus.Topic.ACTIVITIES);
        return e;
    }

    public String nextColor() { return PALETTE.get(list().size() % PALETTE.size()); }

    public int eventCount(long id) { return events.countByActivity(id); }

    public int taskCount(long id) { return tasks.countByActivity(id); }

    /** Deletes the activity together with its events and tasks (cascade). */
    public void delete(long id) {
        repo.delete(id);
        bus.publish(DataBus.Topic.ALL);
    }
}
