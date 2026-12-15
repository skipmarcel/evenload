package com.evenload.api.grid;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The demo: one hot summer day at a made-up utility. Every number here is invented to behave realistically; none of it
 * is real utility data.
 */
@Component
public class HotDay implements GridDay {

    private static final double LIMIT_MW = 500;

    /** In the order to call on them: the ones people notice least come first. */
    private static final List<DeviceGroup> GROUPS = List.of(
            new DeviceGroup("pumps", "Irrigation pumps", 900, 30, 0.95, new Recovery(1.0, 8 * 60, 22 * 60)),
            new DeviceGroup("ev", "EV chargers", 5_000, 1.4, 0.90, new Recovery(1.0, 6 * 60, 23 * 60)),
            new DeviceGroup("water", "Water heaters", 20_000, 0.4, 0.90, new Recovery(0.9, 90, null)),
            new DeviceGroup("ac", "Air conditioners", 30_000, 0.9, 0.85, new Recovery(0.6, 60, null)));

    @Override
    public String id() {
        return "demo";
    }

    @Override
    public double limitMw() {
        return LIMIT_MW;
    }

    @Override
    public List<DeviceGroup> groups() {
        return GROUPS;
    }

    /** A steady base, a small morning bump, warm-afternoon cooling, and the evening peak when people get home. */
    @Override
    public double[] forecast() {
        double[] load = new double[Day.STEPS];
        for (int i = 0; i < load.length; i++) {
            double hour = i * Day.STEP_HOURS;
            load[i] = 285 + bump(hour, 7.5, 1.4, 35) + bump(hour, 15, 3.6, 130) + bump(hour, 18.6, 1.7, 184);
        }
        return load;
    }

    /** A smooth hill in the day's demand, centred on an hour. */
    public static double bump(double hour, double centre, double width, double height) {
        double distance = (hour - centre) / width;
        return height * Math.exp(-distance * distance / 2);
    }
}
