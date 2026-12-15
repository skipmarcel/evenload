package com.evenload.api.austin;

import com.evenload.api.grid.GridDay;
import com.evenload.api.grid.HotDay;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Finds the day someone asked for: "demo", "today", or a past date. It remembers weather, to go easy on Open-Meteo. */
@Component
public class Days {

    public static final LocalDate FIRST = LocalDate.of(2021, 1, 1);
    private static final int PAST_AFTER_DAYS = 7;   // weather records take a few days to settle
    private static final Duration FORECAST_LASTS = Duration.ofMinutes(30);

    private record Forecast(AustinDay day, Instant fetchedAt) {}

    private final HotDay demo;
    private final AustinWeather weather;
    private final DemandModel model;
    private final Clock clock;
    private final Map<LocalDate, AustinDay> past = new ConcurrentHashMap<>();
    private Forecast latest;

    @Autowired
    public Days(HotDay demo, AustinWeather weather, DemandModel model) {
        this(demo, weather, model, Clock.systemUTC());
    }

    Days(HotDay demo, AustinWeather weather, DemandModel model, Clock clock) {
        this.demo = demo;
        this.weather = weather;
        this.model = model;
        this.clock = clock;
    }

    /** "today" becomes today's date in Austin, so an approved event stays with its own day after midnight. */
    public String idOf(String asked) {
        return asked.equals("today") ? today().toString() : asked;
    }

    public GridDay find(String asked) {
        if (asked.equals(demo.id())) return demo;
        LocalDate date = parse(idOf(asked));
        LocalDate today = today();
        if (date.equals(today)) return forecast(today);

        LocalDate last = today.minusDays(PAST_AFTER_DAYS);
        if (date.isBefore(FIRST) || date.isAfter(last)) {
            throw new IllegalArgumentException("Choose today, or a date from %s to %s.".formatted(FIRST, last));
        }
        return past.computeIfAbsent(date, d -> model.day(d, false, weather.past(d)));
    }

    private synchronized AustinDay forecast(LocalDate today) {
        boolean fresh = latest != null && latest.day().date().equals(today)
                && clock.instant().isBefore(latest.fetchedAt().plus(FORECAST_LASTS));
        if (!fresh) latest = new Forecast(model.day(today, true, weather.forecast(today)), clock.instant());
        return latest.day();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(AustinWeather.AUSTIN));
    }

    private static LocalDate parse(String id) {
        try {
            return LocalDate.parse(id);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("\"" + id + "\" isn't a day. Use demo, today, or a date such as 2023-08-17.");
        }
    }
}
