package com.evenload.api.austin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.evenload.api.grid.HotDay;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Which day you get, and when the weather is fetched again. */
class DaysTest {

    private final HotDay demo = new HotDay();
    private final AustinWeather weather = mock(AustinWeather.class);
    private final Clock clock = mock(Clock.class);
    private final Days days = new Days(demo, weather, new DemandModel(demo), clock);

    @BeforeEach
    void mildWeather() {
        when(weather.forecast(any())).thenReturn(steady(60));
        when(weather.past(any())).thenReturn(steady(95));
        when(clock.withZone(any())).thenAnswer(call -> Clock.fixed(clock.instant(), call.getArgument(0)));
        timeIs("2026-12-16T03:00:00Z");   // 9 pm on the 15th in Austin
    }

    @Test
    @DisplayName("today means today in Austin, even when it's already tomorrow in UTC")
    void todayInAustin() {
        assertThat(days.find("today").id()).isEqualTo("2026-12-15");
        assertThat(days.find("2026-12-15")).isSameAs(days.find("today"));
    }

    @Test
    @DisplayName("a forecast is kept for 30 minutes, then fetched again")
    void forecastExpires() {
        days.find("today");
        timeIs("2026-12-16T03:29:00Z");
        days.find("today");
        verify(weather, times(1)).forecast(any());

        timeIs("2026-12-16T03:30:00Z");
        days.find("today");
        verify(weather, times(2)).forecast(any());
    }

    @Test
    @DisplayName("a past day is only fetched once")
    void pastIsKept() {
        days.find("2023-08-17");
        days.find("2023-08-17");

        verify(weather, times(1)).past(LocalDate.of(2023, 8, 17));
    }

    @Test
    @DisplayName("the demo day never needs the weather")
    void demoNeedsNoWeather() {
        assertThat(days.find("demo")).isSameAs(demo);
        verify(weather, times(0)).forecast(any());
    }

    @Test
    @DisplayName("days with no settled weather, and things that aren't days, are refused")
    void refusesOtherDays() {
        for (String id : new String[] {"2020-12-31", "2026-12-09", "2026-12-16", "tuesday"}) {
            assertThatThrownBy(() -> days.find(id)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(days.find("2026-12-08").id()).isEqualTo("2026-12-08");
    }

    private void timeIs(String instant) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
    }

    private static double[] steady(double degrees) {
        double[] day = new double[288];
        Arrays.fill(day, degrees);
        return day;
    }
}
