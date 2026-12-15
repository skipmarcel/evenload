package com.evenload.api.austin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Reading Open-Meteo's answers, without using the internet. In these answers each UTC hour is one degree warmer. */
class AustinWeatherTest {

    private static final LocalDate SUMMER = LocalDate.of(2023, 8, 17), WINTER = LocalDate.of(2023, 12, 17);

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer openMeteo = MockRestServiceServer.bindTo(builder).build();
    private final AustinWeather weather = new AustinWeather(builder);

    @Test
    @DisplayName("in summer, midnight in Austin is 5 am UTC")
    void summerTime() {
        answer(SUMMER, 48);

        double[] day = weather.past(SUMMER);

        assertThat(day).hasSize(288);
        assertThat(day[0]).isEqualTo(5);
        assertThat(day[6]).isCloseTo(5.5, within(1e-9));   // half past midnight is halfway between two hours
        assertThat(day[12 * 23]).isEqualTo(28);
    }

    @Test
    @DisplayName("in winter, midnight in Austin is 6 am UTC")
    void winterTime() {
        answer(WINTER, 48);

        assertThat(weather.past(WINTER)[0]).isEqualTo(6);
    }

    @Test
    @DisplayName("the forecast and the past come from different addresses")
    void addresses() {
        openMeteo.expect(requestTo(allOf(containsString("//api.open-meteo.com/v1/forecast"), containsString("start_date=2023-08-17"),
                containsString("end_date=2023-08-18")))).andRespond(withSuccess(json(SUMMER, 48), MediaType.APPLICATION_JSON));

        weather.forecast(SUMMER);

        openMeteo.verify();
    }

    @Test
    @DisplayName("an answer with hours missing is refused, not guessed at")
    void gaps() {
        answer(SUMMER, 20);

        assertThatThrownBy(() -> weather.past(SUMMER)).isInstanceOf(AustinWeather.UnavailableException.class);
    }

    @Test
    @DisplayName("when Open-Meteo is down, the message says so")
    void down() {
        openMeteo.expect(requestTo(containsString("open-meteo"))).andRespond(withServerError());

        assertThatThrownBy(() -> weather.past(SUMMER))
                .isInstanceOf(AustinWeather.UnavailableException.class).hasMessageContaining("Open-Meteo");
    }

    private void answer(LocalDate date, int hours) {
        openMeteo.expect(requestTo(containsString("//archive-api.open-meteo.com/v1/archive")))
                .andRespond(withSuccess(json(date, hours), MediaType.APPLICATION_JSON));
    }

    private static String json(LocalDate date, int hours) {
        long midnight = date.atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        String times = IntStream.range(0, hours).mapToObj(h -> "" + (midnight + h * 3600L)).collect(Collectors.joining(","));
        String values = IntStream.range(0, hours).mapToObj(h -> h + ".0").collect(Collectors.joining(","));
        return "{\"latitude\":30.2,\"hourly\":{\"time\":[%s],\"temperature_2m\":[%s]}}".formatted(times, values);
    }
}
