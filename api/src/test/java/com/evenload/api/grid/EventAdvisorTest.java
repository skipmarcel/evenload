package com.evenload.api.grid;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What the software recommends to the operator for the demo day. */
class EventAdvisorTest {

    private final EventPlanner planner = new EventPlanner();
    private final HotDay day = new HotDay();
    private final EventAdvisor advisor = new EventAdvisor(planner);

    @Test
    @DisplayName("the demo day goes over the limit in the evening if nobody acts")
    void theDayNeedsAnEvent() {
        assertThat(max(day.forecast())).isGreaterThan(day.limitMw());
    }

    @Test
    @DisplayName("the recommended event keeps the whole day under the limit, rebound included")
    void recommendationStaysUnderTheLimit() {
        EventPlan plan = advisor.recommend(day).orElseThrow();

        assertThat(max(planner.simulate(day.forecast(), day.groups(), plan))).isLessThanOrEqualTo(day.limitMw());
    }

    @Test
    @DisplayName("the same event without a staged return would break the limit again")
    void stagingIsWhatMakesItWork() {
        EventPlan plan = advisor.recommend(day).orElseThrow();
        EventPlan allAtOnce = new EventPlan(plan.groupIds(), plan.startMinute(), plan.endMinute(), 0);

        assertThat(plan.returnMinutes()).isPositive();
        assertThat(max(planner.simulate(day.forecast(), day.groups(), allAtOnce))).isGreaterThan(day.limitMw());
    }

    @Test
    @DisplayName("a mild day needs no event")
    void noEventOnAMildDay() {
        double[] mild = Arrays.stream(day.forecast()).map(mw -> mw * 0.7).toArray();

        assertThat(advisor.recommend(mild, day.limitMw(), day.groups())).isEmpty();
    }

    private static double max(double[] load) {
        return Arrays.stream(load).max().orElseThrow();
    }
}
