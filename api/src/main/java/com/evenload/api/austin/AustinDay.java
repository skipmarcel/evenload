package com.evenload.api.austin;

import com.evenload.api.grid.DeviceGroup;
import com.evenload.api.grid.GridDay;
import java.time.LocalDate;
import java.util.List;

/**
 * A day with Austin's real weather. The demand is still an estimate for a made-up utility: see DemandModel.
 *
 * @param live         true for today's forecast, false for a day that has already happened
 * @param temperatures in °F, one for each 5-minute step
 */
public record AustinDay(LocalDate date, boolean live, double highF, double lowF, double[] temperatures, double limitMw,
                        List<DeviceGroup> groups, double[] forecast) implements GridDay {

    @Override
    public String id() {
        return date.toString();
    }
}
