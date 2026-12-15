package com.evenload.api.grid;

import java.util.List;
import org.springframework.stereotype.Component;

/** Works out what an event does to the day's load. No state, no clock: the same plan always gives the same answer. */
@Component
public class EventPlanner {

    /** The day's load, in MW, if this plan goes ahead. */
    public double[] simulate(double[] forecast, List<DeviceGroup> groups, EventPlan plan) {
        double[] load = forecast.clone();
        for (DeviceGroup group : groups) {
            if (plan.groupIds().contains(group.id())) apply(load, group, plan);
        }
        return load;
    }

    /** Splits a group into equal batches. The first returns when the event ends, and one more every 5 minutes after that. */
    private void apply(double[] load, DeviceGroup group, EventPlan plan) {
        int batches = plan.returnMinutes() / Day.STEP_MINUTES + 1;
        double batchMw = group.reductionMw() / batches;
        int start = step(plan.startMinute());

        for (int batch = 0; batch < batches; batch++) {
            int back = step(plan.endMinute()) + batch;
            for (int i = start; i < Math.min(back, Day.STEPS); i++) load[i] -= batchMw;

            double skippedMwh = batchMw * (back - start) * Day.STEP_HOURS;
            catchUp(load, group.recovery(), back, skippedMwh * group.recovery().share());
        }
    }

    /**
     * Adds the energy a batch takes back. Right after an event it's strongest at first and then fades, like an air
     * conditioner running flat out in a warm house. Overnight it's spread evenly. Anything past midnight falls on tomorrow.
     */
    private void catchUp(double[] load, Recovery recovery, int back, double mwh) {
        int steps = step(recovery.minutes());
        int from = recovery.isOvernight() ? Math.max(back, step(recovery.startMinute())) : back;
        double totalWeight = recovery.isOvernight() ? steps : steps * (steps + 1) / 2.0;

        for (int k = 0; k < steps && from + k < Day.STEPS; k++) {
            double weight = recovery.isOvernight() ? 1 : steps - k;
            load[from + k] += mwh * weight / totalWeight / Day.STEP_HOURS;
        }
    }

    private static int step(int minute) {
        return minute / Day.STEP_MINUTES;
    }
}
