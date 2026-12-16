package com.evenload.api.austin;

import com.evenload.api.grid.Day;
import com.evenload.api.grid.DeviceGroup;
import com.evenload.api.grid.HotDay;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Turns Austin's temperatures into demand for the made-up utility. It's an estimate, not Austin Energy's real load. The
 * numbers were chosen so that, with the weather of 2021 to 2025, only the hottest days go over the 500 MW limit.
 */
@Component
public class DemandModel {

    private static final double COOLING_ABOVE_F = 65, COOLING_MW_PER_DEGREE = 4;
    private static final double HEATING_BELOW_F = 50, HEATING_MW_PER_DEGREE = 3;
    private static final double FULL_COOLING_F = 100;   // air conditioners give up their full amount on a day this hot

    private final HotDay utility;

    public DemandModel(HotDay utility) {
        this.utility = utility;
    }

    /** @param temperatures in °F, one for each 5-minute step */
    public AustinDay day(LocalDate date, boolean live, double[] temperatures) {
        double high = Arrays.stream(temperatures).max().orElseThrow();
        double low = Arrays.stream(temperatures).min().orElseThrow();
        return new AustinDay(date, live, high, low, temperatures, utility.limitMw(), groups(high), demand(temperatures));
    }

    /** The same habits every day (a base, a morning bump, an evening peak), plus whatever the weather adds. */
    double[] demand(double[] temperatures) {
        double[] load = new double[Day.STEPS];
        for (int i = 0; i < load.length; i++) {
            double hour = i * Day.STEP_HOURS;
            load[i] = 285 + HotDay.bump(hour, 7.5, 1.4, 35) + HotDay.bump(hour, 18.6, 1.7, 100)
                    + COOLING_MW_PER_DEGREE * Math.max(0, temperatures[i] - COOLING_ABOVE_F)
                    + HEATING_MW_PER_DEGREE * Math.max(0, HEATING_BELOW_F - temperatures[i]);
        }
        return load;
    }

    /** Air conditioners that are barely running can't give much up, so on cooler days they offer less. */
    private List<DeviceGroup> groups(double high) {
        double cooling = Math.clamp((high - COOLING_ABOVE_F) / (FULL_COOLING_F - COOLING_ABOVE_F), 0.0, 1.0);
        return utility.groups().stream()
                .map(g -> g.id().equals("ac")
                        ? new DeviceGroup(g.id(), g.name(), g.devices(), g.kwPerDevice() * cooling, g.responding(), g.recovery())
                        : g)
                .toList();
    }
}
