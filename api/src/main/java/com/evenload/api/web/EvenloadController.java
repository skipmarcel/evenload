package com.evenload.api.web;

import com.evenload.api.austin.AustinDay;
import com.evenload.api.austin.AustinWeather;
import com.evenload.api.austin.Days;
import com.evenload.api.grid.Day;
import com.evenload.api.grid.DeviceGroup;
import com.evenload.api.grid.EventAdvisor;
import com.evenload.api.grid.EventPlan;
import com.evenload.api.grid.EventService;
import com.evenload.api.grid.GridDay;
import com.evenload.api.grid.Outcome;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The web addresses. It only translates between JSON and the rest of the app; the thinking happens there. Every address takes
 * ?day=demo, ?day=today or a past date such as ?day=2023-08-17, and uses the demo day if it's left out.
 */
@RestController
@RequestMapping("/api")
public class EvenloadController {

    public record GroupView(String id, String name, int devices, double responding, double reductionMw) {
        static GroupView of(DeviceGroup g) {
            return new GroupView(g.id(), g.name(), g.devices(), g.responding(), g.reductionMw());
        }
    }

    /** live is true for today's forecast. */
    public record WeatherView(double highF, double lowF, boolean live) {}

    /** recommended is null when the day doesn't need an event, or no event is enough. weather is null on the demo day. */
    public record DayView(String id, WeatherView weather, int stepMinutes, double limitMw, double[] forecast,
                          List<GroupView> groups, EventPlan recommended) {}

    public record PlanRequest(@NotNull Set<@NotNull String> groupIds, @NotNull Integer startMinute, @NotNull Integer endMinute,
                              @NotNull Integer returnMinutes) {
        EventPlan toPlan() {
            return new EventPlan(groupIds, startMinute, endMinute, returnMinutes);
        }
    }

    private final Days days;
    private final EventAdvisor advisor;
    private final EventService service;

    public EvenloadController(Days days, EventAdvisor advisor, EventService service) {
        this.days = days;
        this.advisor = advisor;
        this.service = service;
    }

    @GetMapping("/day")
    public DayView day(@RequestParam(defaultValue = "demo") String day) {
        GridDay found = days.find(day);
        WeatherView weather = found instanceof AustinDay a ? new WeatherView(a.highF(), a.lowF(), a.live()) : null;
        return new DayView(found.id(), weather, Day.STEP_MINUTES, found.limitMw(), found.forecast(),
                found.groups().stream().map(GroupView::of).toList(), advisor.recommend(found).orElse(null));
    }

    @PostMapping("/plans/preview")
    public Outcome preview(@RequestParam(defaultValue = "demo") String day, @Valid @RequestBody PlanRequest request) {
        return service.preview(days.find(day), request.toPlan());
    }

    @GetMapping("/events")
    public List<EventService.Event> events(@RequestParam(defaultValue = "demo") String day) {
        return service.events(days.idOf(day));
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventService.Event approve(@RequestParam(defaultValue = "demo") String day, @Valid @RequestBody PlanRequest request) {
        return service.approve(days.find(day), request.toPlan());
    }

    @DeleteMapping("/events")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@RequestParam(defaultValue = "demo") String day) {
        service.reset(days.idOf(day));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badPlan(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(AustinWeather.UnavailableException.class)
    ProblemDetail noWeather(AustinWeather.UnavailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(EventService.UnsafePlanException.class)
    ProblemDetail unsafe(EventService.UnsafePlanException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler(EventService.AlreadyApprovedException.class)
    ProblemDetail conflict(EventService.AlreadyApprovedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
