package com.evenload.api.web;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evenload.api.austin.AustinWeather;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The whole app, from the web address down, without opening a real port. */
@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    private static final String ALL_GROUPS = "[\"pumps\",\"ev\",\"water\",\"ac\"]";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AustinWeather weather;   // so the tests never use the internet

    @Test
    @DisplayName("GET /api/day gives the forecast, the limit, the devices and a recommended plan")
    void day() throws Exception {
        mvc.perform(get("/api/day"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forecast", hasSize(288)))
                .andExpect(jsonPath("$.limitMw").value(500.0))
                .andExpect(jsonPath("$.groups", hasSize(4)))
                .andExpect(jsonPath("$.groups[0].reductionMw", closeTo(25.65, 0.01)))
                .andExpect(jsonPath("$.recommended.returnMinutes").value(greaterThan(0)));
    }

    @Test
    @DisplayName("a preview says whether a plan works")
    void preview() throws Exception {
        send("/api/plans/preview", plan(ALL_GROUPS, 990, 1185, 60))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.load", hasSize(288)))
                .andExpect(jsonPath("$.underLimit").value(true));
    }

    @Test
    @DisplayName("a preview shows the rebound when everything returns at once")
    void previewRebound() throws Exception {
        send("/api/plans/preview", plan(ALL_GROUPS, 990, 1185, 0))
                .andExpect(jsonPath("$.underLimit").value(false))
                .andExpect(jsonPath("$.reboundPeakMw").value(greaterThan(552.0)));
    }

    @Test
    @DisplayName("approving a plan returns the event")
    void approve() throws Exception {
        send("/api/events", plan(ALL_GROUPS, 990, 1185, 60))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.day").value("demo"))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("a plan that breaks the limit can't be approved, whatever the screen says")
    void refusesUnsafePlan() throws Exception {
        send("/api/events", plan(ALL_GROUPS, 990, 1185, 0))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("over the limit")));

    }

    @Test
    @DisplayName("mistakes in a plan get a clear message")
    void badPlans() throws Exception {
        send("/api/plans/preview", plan(ALL_GROUPS, 1185, 990, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("end after it starts")));
        send("/api/plans/preview", plan("[\"toasters\"]", 990, 1185, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("toasters")));
        send("/api/plans/preview", "{}").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("an Austin day comes with its weather, and an approved event remembers it")
    void austinDay() throws Exception {
        double[] hot = new double[288];
        Arrays.fill(hot, 90);
        when(weather.past(any())).thenReturn(hot);

        mvc.perform(get("/api/day?day=2023-08-17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("2023-08-17"))
                .andExpect(jsonPath("$.weather.highF").value(90.0))
                .andExpect(jsonPath("$.weather.live").value(false))
                .andExpect(jsonPath("$.weather.temperatures", hasSize(288)));

        send("/api/events?day=2023-08-17", plan(ALL_GROUPS, 990, 1185, 60))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.day").value("2023-08-17"));
    }

    @Test
    @DisplayName("when the weather is down, Austin days say so and the demo day still works")
    void weatherDown() throws Exception {
        when(weather.forecast(any())).thenThrow(new AustinWeather.UnavailableException(null));

        mvc.perform(get("/api/day?day=today"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail", containsString("Open-Meteo")));
        mvc.perform(get("/api/day")).andExpect(status().isOk()).andExpect(jsonPath("$.weather").doesNotExist());
        mvc.perform(get("/api/day?day=tuesday")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a returning browser always gets the current screen, never \"nothing has changed\"")
    void freshScreenAfterADeploy() throws Exception {
        mvc.perform(get("/index.html").header("If-Modified-Since", "Fri, 01 Jan 2100 00:00:00 GMT"))
                .andExpect(status().isOk());
    }

    private ResultActions send(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String plan(String groups, int start, int end, int back) {
        return "{\"groupIds\":%s,\"startMinute\":%d,\"endMinute\":%d,\"returnMinutes\":%d}".formatted(groups, start, end, back);
    }
}
