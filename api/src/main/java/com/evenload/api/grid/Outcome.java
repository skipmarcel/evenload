package com.evenload.api.grid;

import java.util.Arrays;

/**
 * What a plan achieves.
 *
 * @param reboundPeakMw the highest load once the event has ended
 */
public record Outcome(double[] load, double peakBeforeMw, double peakAfterMw, int peakAfterMinute,
                      double reboundPeakMw, boolean underLimit) {

    static Outcome of(double[] forecast, double[] load, EventPlan plan, double limitMw) {
        int highest = 0;
        double rebound = 0;
        for (int i = 0; i < load.length; i++) {
            if (load[i] > load[highest]) highest = i;
            if (i * Day.STEP_MINUTES >= plan.endMinute()) rebound = Math.max(rebound, load[i]);
        }
        double before = Arrays.stream(forecast).max().orElseThrow();
        return new Outcome(load, before, load[highest], highest * Day.STEP_MINUTES, rebound, load[highest] <= limitMw);
    }
}
