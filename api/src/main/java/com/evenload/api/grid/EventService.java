package com.evenload.api.grid;

import java.time.Clock;
import java.time.Instant;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Previews plans and approves events. Approving works the plan out again here rather than trusting the browser, because
 * in real life this step would switch off real equipment. Nothing is stored here: each visitor's browser keeps its own events.
 */
@Service
public class EventService {

    public enum Status { APPROVED }

    public record Event(String day, EventPlan plan, Outcome outcome, Status status, Instant approvedAt) {}

    /** The plan would leave the day over the limit. */
    public static class UnsafePlanException extends RuntimeException {
        UnsafePlanException(String message) { super(message); }
    }

    private final EventPlanner planner;
    private final Clock clock = Clock.systemUTC();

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

    public Event approve(GridDay day, EventPlan plan) {
        Outcome outcome = preview(day, plan);
        if (!outcome.underLimit()) {
            throw new UnsafePlanException("This plan still reaches %.0f MW, over the limit of %.0f MW."
                    .formatted(outcome.peakAfterMw(), day.limitMw()));
        }
        return new Event(day.id(), plan, outcome, Status.APPROVED, clock.instant());
    }
}
