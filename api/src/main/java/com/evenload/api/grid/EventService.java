package com.evenload.api.grid;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Previews plans and approves events. Approving works the plan out again here rather than trusting the browser, because
 * in real life this step would switch off real equipment. Events are kept in memory for now, so a restart clears them.
 */
@Service
public class EventService {

    public enum Status { APPROVED }

    public record Event(int id, String day, EventPlan plan, Outcome outcome, Status status, Instant approvedAt) {}

    /** The plan would leave the day over the limit. */
    public static class UnsafePlanException extends RuntimeException {
        UnsafePlanException(String message) { super(message); }
    }

    /** There's already an approved event for that day. */
    public static class AlreadyApprovedException extends RuntimeException {
        AlreadyApprovedException(String message) { super(message); }
    }

    private final EventPlanner planner;
    private final List<Event> events = new ArrayList<>();
    private final Clock clock = Clock.systemUTC();
    private int lastId = 0;

    public EventService(EventPlanner planner) {
        this.planner = planner;
    }

    public Outcome preview(GridDay day, EventPlan plan) {
        var known = day.groups().stream().map(DeviceGroup::id).collect(Collectors.toSet());
        for (String id : plan.groupIds()) {
            if (!known.contains(id)) throw new IllegalArgumentException("There's no group of devices called \"" + id + "\".");
        }
        double[] forecast = day.forecast();
        return Outcome.of(forecast, planner.simulate(forecast, day.groups(), plan), plan, day.limitMw());
    }

    /** synchronized: if two operators approve at the same moment, only one gets through. */
    public synchronized Event approve(GridDay day, EventPlan plan) {
        Outcome outcome = preview(day, plan);
        if (!outcome.underLimit()) {
            throw new UnsafePlanException("This plan still reaches %.0f MW, over the limit of %.0f MW."
                    .formatted(outcome.peakAfterMw(), day.limitMw()));
        }
        if (!events(day.id()).isEmpty()) throw new AlreadyApprovedException("There's already an approved event for this day.");
        Event event = new Event(++lastId, day.id(), plan, outcome, Status.APPROVED, clock.instant());
        events.add(event);
        return event;
    }

    public synchronized List<Event> events(String dayId) {
        return events.stream().filter(e -> e.day().equals(dayId)).toList();
    }

    /** For the demo: forget a day's event, so it can be planned again. */
    public synchronized void reset(String dayId) {
        events.removeIf(e -> e.day().equals(dayId));
    }
}
