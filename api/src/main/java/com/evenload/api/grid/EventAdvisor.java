package com.evenload.api.grid;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Recommends an event; a person still has to approve it. It disturbs as few people as possible: it calls on the groups in
 * order until there's enough, then picks the quickest return whose rebound stays under the limit.
 */
@Component
public class EventAdvisor {

    private static final double SAFETY_MARGIN = 0.99;   // aim for 1% below the limit, since forecasts are never exact
    private static final int QUARTER_HOUR = 15;

    private final EventPlanner planner;

    public EventAdvisor(EventPlanner planner) {
        this.planner = planner;
    }

    public Optional<EventPlan> recommend(GridDay day) {
        return recommend(day.forecast(), day.limitMw(), day.groups());
    }

    /** Empty when the day stays under the limit by itself, or when no event would be enough. */
    public Optional<EventPlan> recommend(double[] forecast, double limitMw, List<DeviceGroup> groups) {
        double target = limitMw * SAFETY_MARGIN;
        if (peak(forecast) <= limitMw) return Optional.empty();

        int first = 0, last = forecast.length - 1;
        while (forecast[first] <= target) first++;
        while (forecast[last] <= target) last--;
        int start = first * Day.STEP_MINUTES / QUARTER_HOUR * QUARTER_HOUR;   // rounded down to a quarter hour
        int end = Math.min(Day.MINUTES, ((last + 1) * Day.STEP_MINUTES + QUARTER_HOUR - 1) / QUARTER_HOUR * QUARTER_HOUR);   // and up

        Set<String> chosen = new LinkedHashSet<>();
        for (DeviceGroup group : groups) {
            chosen.add(group.id());
            for (int back = 0; back <= EventPlan.MAX_RETURN_MINUTES; back += QUARTER_HOUR) {
                EventPlan plan = new EventPlan(chosen, start, end, back);
                if (peak(planner.simulate(forecast, groups, plan)) <= target) return Optional.of(plan);
            }
        }
        return Optional.empty();
    }

    private static double peak(double[] load) {
        return Arrays.stream(load).max().orElseThrow();
    }
}
