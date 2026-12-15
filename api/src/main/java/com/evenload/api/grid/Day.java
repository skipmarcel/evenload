package com.evenload.api.grid;

/** One day, cut into 5-minute steps. Every load curve in the app is an array of STEPS values, in megawatts. */
public final class Day {
    public static final int STEP_MINUTES = 5;
    public static final int MINUTES = 24 * 60;
    public static final int STEPS = MINUTES / STEP_MINUTES;
    public static final double STEP_HOURS = STEP_MINUTES / 60.0;

    private Day() {}
}
