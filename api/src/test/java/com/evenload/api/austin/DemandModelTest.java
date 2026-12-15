package com.evenload.api.austin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.evenload.api.grid.EventAdvisor;
import com.evenload.api.grid.EventPlanner;
import com.evenload.api.grid.HotDay;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** How temperature becomes demand. */
class DemandModelTest {

    private final DemandModel model = new DemandModel(new HotDay());
    private final EventAdvisor advisor = new EventAdvisor(new EventPlanner());

    @Test
    @DisplayName("each degree above 65 adds 4 MW, and each degree below 50 adds 3 MW")
    void weatherAddsDemand() {
        double mild = model.demand(steady(60))[0];

        assertThat(model.demand(steady(75))[0] - mild).isCloseTo(40, within(1e-9));
        assertThat(model.demand(steady(40))[0] - mild).isCloseTo(30, within(1e-9));
        assertThat(model.demand(steady(50))[0]).isEqualTo(mild);
    }

    @Test
    @DisplayName("a 106 degree afternoon needs an event, and there's one that works")
    void hotDay() {
        AustinDay day = day(81, 106);

        assertThat(Arrays.stream(day.forecast()).max().orElseThrow()).isGreaterThan(day.limitMw());
        assertThat(advisor.recommend(day)).isPresent();
    }

    @Test
    @DisplayName("a mild December day needs no event, and air conditioners have nothing to give")
    void decemberDay() {
        AustinDay day = day(40, 62);

        assertThat(advisor.recommend(day)).isEmpty();
        assertThat(day.groups().get(3).reductionMw()).isZero();
    }

    /** Warmest at 5 pm, coolest at 5 am. */
    private AustinDay day(double low, double high) {
        double[] temperatures = new double[288];
        for (int i = 0; i < 288; i++) {
            temperatures[i] = (high + low) / 2 + (high - low) / 2 * Math.cos((i / 12.0 - 17) / 24 * 2 * Math.PI);
        }
        return model.day(LocalDate.of(2023, 8, 17), false, temperatures);
    }

    private static double[] steady(double degrees) {
        double[] day = new double[288];
        Arrays.fill(day, degrees);
        return day;
    }
}
