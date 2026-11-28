package com.studyhub.service;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Publish/subscribe channel signalling that persisted data changed. Views subscribe and refresh,
 * which keeps the dashboard, calendar, class pages, etc. consistent with each other.
 */
public class DataBus {
    public enum Topic { COURSES, ASSIGNMENTS, ACTIVITIES, EVENTS, TASKS, SETTINGS, ALL }

    private final List<Consumer<Topic>> listeners = new CopyOnWriteArrayList<>();
    private int suspended = 0;
    private boolean pending = false;

    public void subscribe(Consumer<Topic> listener) { listeners.add(listener); }

    public void unsubscribe(Consumer<Topic> listener) { listeners.remove(listener); }

    public void publish(Topic topic) {
        if (suspended > 0) {
            pending = true;
            return;
        }
        for (Consumer<Topic> l : listeners) l.accept(topic);
    }

    /** Batches several mutations into a single ALL notification. */
    public void batch(Runnable work) {
        suspended++;
        try {
            work.run();
        } finally {
            suspended--;
            if (suspended == 0 && pending) {
                pending = false;
                publish(Topic.ALL);
            }
        }
    }
}
