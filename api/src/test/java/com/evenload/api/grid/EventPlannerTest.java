package com.evenload.api.grid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The rules of an event, on a flat 100 MW day so every expected number can be worked out by hand. */
class EventPlannerTest {

    private static final int FIVE_PM = 17 * 60, EIGHT_PM = 20 * 60;

    /** 10,000 devices that each give up 1 kW, all responding: exactly 10 MW. They take back 60% of it within an hour. */
    private static final DeviceGroup AIR_CON =
            new DeviceGroup("ac", "Air conditioners", 10_000, 1.0, 1.0, new Recovery(0.6, 60, null));

    /** 1,000 pumps of 20 kW: 20 MW. They water overnight instead, from 10pm for 8 hours. */
    private static final DeviceGroup PUMPS =
            new DeviceGroup("pumps", "Irrigation pumps", 1_000, 20.0, 1.0, new Recovery(1.0, 480, 22 * 60));

    private final EventPlanner planner = new EventPlanner();
    private final double[] flatDay = flat(100);

    @Test
    @DisplayName("devices use less power during the event, and nothing changes before it")
    void reducesLoadDuringTheEvent() {
        double[] load = planner.simulate(flatDay, List.of(AIR_CON), event(0, "ac"));

        assertThat(at(load, FIVE_PM - 5)).isEqualTo(100);
        assertThat(at(load, FIVE_PM)).isEqualTo(90);
        assertThat(at(load, EIGHT_PM - 5)).isEqualTo(90);
    }

    @Test
    @DisplayName("devices that opt out or are offline don't count")
    void onlyRespondingDevicesCount() {
        DeviceGroup eightyPercent = new DeviceGroup("ac", "Air conditioners", 10_000, 1.0, 0.8, new Recovery(0.6, 60, null));

        double[] load = planner.simulate(flatDay, List.of(eightyPercent), event(0, "ac"));

        assertThat(at(load, FIVE_PM)).isEqualTo(92);
    }

    @Test
    @DisplayName("groups that weren't chosen are left alone")
    void ignoresGroupsThatWereNotChosen() {
        double[] load = planner.simulate(flatDay, List.of(AIR_CON, PUMPS), event(0, "ac"));

        assertThat(at(load, FIVE_PM)).isEqualTo(90);
    }

    @Test
    @DisplayName("when everything returns at once, the load jumps above normal: the rebound")
    void returningAllAtOnceCausesARebound() {
        double[] load = planner.simulate(flatDay, List.of(AIR_CON), event(0, "ac"));

        assertThat(at(load, EIGHT_PM)).isGreaterThan(130);
        assertThat(at(load, EIGHT_PM + 60)).isEqualTo(100);
    }

    @Test
    @DisplayName("returning in stages makes the rebound smaller")
    void stagedReturnSoftensTheRebound() {
        double allAtOnce = max(planner.simulate(flatDay, List.of(AIR_CON), event(0, "ac")));
        double staged = max(planner.simulate(flatDay, List.of(AIR_CON), event(90, "ac")));

        assertThat(staged).isLessThan(allAtOnce - 10);
    }

    @Test
    @DisplayName("the rebound pays back exactly the share of energy the devices need to recover")
    void reboundEnergyMatchesTheRecoveryShare() {
        double[] load = planner.simulate(flatDay, List.of(AIR_CON), event(0, "ac"));

        // 10 MW for 3 hours is 30 MWh not used; 60% comes back, so the day is 12 MWh lighter overall.
        assertThat(energy(flatDay) - energy(load)).isCloseTo(12, within(0.001));
    }

    @Test
    @DisplayName("irrigation moves to the night, and water meant for after midnight isn't lost")
    void pumpsCatchUpOvernight() {
        double[] load = planner.simulate(flatDay, List.of(PUMPS), event(0, "pumps"));

        assertThat(at(load, FIVE_PM)).isEqualTo(80);
        assertThat(at(load, EIGHT_PM)).isEqualTo(100);
        assertThat(at(load, 22 * 60)).isGreaterThan(100);
        assertThat(at(load, 2 * 60)).isEqualTo(100);   // the next night belongs to tomorrow, so this morning is untouched
    }

    @Test
    @DisplayName("an event that ends before it starts is refused")
    void refusesABackwardsWindow() {
        assertThatThrownBy(() -> new EventPlan(Set.of("ac"), EIGHT_PM, FIVE_PM, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("end after it starts");
    }

    @Test
    @DisplayName("an event with no devices is refused")
    void refusesAnEmptyEvent() {
        assertThatThrownBy(() -> new EventPlan(Set.of(), FIVE_PM, EIGHT_PM, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one");
    }

    private static EventPlan event(int returnMinutes, String... groups) {
        return new EventPlan(Set.of(groups), FIVE_PM, EIGHT_PM, returnMinutes);
    }

    private static double[] flat(double mw) {
        double[] day = new double[Day.STEPS];
        Arrays.fill(day, mw);
        return day;
    }

    private static double at(double[] load, int minute) {
        return Math.round(load[minute / Day.STEP_MINUTES] * 1e6) / 1e6;
    }

    private static double max(double[] load) {
        return Arrays.stream(load).max().orElseThrow();
    }

    private static double energy(double[] load) {
        return Arrays.stream(load).sum() * Day.STEP_HOURS;
    }
}
