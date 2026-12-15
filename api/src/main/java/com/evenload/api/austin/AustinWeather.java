package com.evenload.api.austin;

import com.evenload.api.grid.Day;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Austin's temperatures from Open-Meteo, which is free for non-commercial use and needs no key. */
@Component
public class AustinWeather {

    public static final ZoneId AUSTIN = ZoneId.of("America/Chicago");

    private static final String FORECAST = "https://api.open-meteo.com/v1/forecast";
    private static final String PAST = "https://archive-api.open-meteo.com/v1/archive";
    private static final String QUERY = "?latitude=30.27&longitude=-97.74&hourly=temperature_2m&temperature_unit=fahrenheit"
            + "&timeformat=unixtime&timezone=UTC&start_date={from}&end_date={to}";

    /** Open-Meteo didn't answer, or its answer had gaps. */
    public static class UnavailableException extends RuntimeException {
        public UnavailableException(Throwable cause) {
            super("Austin's weather isn't available from Open-Meteo right now. Try again in a minute, or use the demo day.", cause);
        }
    }

    record Response(Hourly hourly) {}

    record Hourly(List<Long> time, @JsonProperty("temperature_2m") List<Double> temperatures) {}

    private final RestClient http;

    @Autowired
    public AustinWeather() {
        this(RestClient.builder().requestFactory(withTimeouts()));
    }

    AustinWeather(RestClient.Builder builder) {
        this.http = builder.build();
    }

    /** Today's forecast temperatures in °F, one for each 5-minute step. */
    public double[] forecast(LocalDate date) {
        return fetch(FORECAST, date);
    }

    /** The temperatures on a day that has already happened. */
    public double[] past(LocalDate date) {
        return fetch(PAST, date);
    }

    /**
     * Asks in UTC and converts here: Open-Meteo's own local times ignore summer time on past dates, which would put every
     * summer day an hour out. An Austin day runs into the next UTC day, so it asks for both.
     */
    private double[] fetch(String address, LocalDate date) {
        try {
            Response response = http.get().uri(address + QUERY, date, date.plusDays(1)).retrieve().body(Response.class);
            Map<Long, Double> byHour = new HashMap<>();
            for (int i = 0; i < response.hourly().time().size(); i++) {
                byHour.put(response.hourly().time().get(i), response.hourly().temperatures().get(i));
            }
            double[] day = new double[Day.STEPS];
            for (int i = 0; i < day.length; i++) day[i] = at(byHour, date, i * Day.STEP_MINUTES);
            return day;
        } catch (RestClientException | NullPointerException | IndexOutOfBoundsException e) {   // the last two: missing values
            throw new UnavailableException(e);
        }
    }

    /** The temperature at a time on Austin's clocks, on a straight line between the hours either side. */
    private static double at(Map<Long, Double> byHour, LocalDate date, int minute) {
        long second = date.atTime(minute / 60, minute % 60).atZone(AUSTIN).toEpochSecond();
        long hour = second - second % 3600;
        double part = (second - hour) / 3600.0;
        return byHour.get(hour) * (1 - part) + byHour.get(hour + 3600) * part;
    }

    private static JdkClientHttpRequestFactory withTimeouts() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        return factory;
    }
}
