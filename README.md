# Evenload

**[Try it live](https://evenload.vercel.app)**

On a hot evening, a city's electricity use can climb past what its grid can safely supply. Evenload plans a way through: it turns some devices down during the peak, then brings them back in groups.

Bringing them back is the hard part. Air conditioners and water heaters catch up when they switch on again, so returning everything at once can cause a new peak that's higher than the one you avoided. On the demo day:

| | Highest demand | Limit |
|---|---|---|
| No event | 552 MW | 500 MW |
| Event, devices return all at once | 595 MW | 500 MW |
| Event, devices return over 60 minutes | 490 MW | 500 MW |

This is a self-initiated project. The utility, its devices and its demand are simulated. The weather can be real: you can plan for

- **Demo day**: a made-up hot day, with no internet needed
- **Austin today**: today's forecast for Austin, Texas
- **Austin on a past day**: any date from 2021 until a week ago. It starts on August 17, 2023, when it reached 107°F

Weather data by [Open-Meteo](https://open-meteo.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)). It needs no key, and is free for non-commercial use.

## Run it

You need Java 21 and Node 22 or newer. On a Mac:

```
./start.sh
```

Then open http://localhost:5180. Press Ctrl+C to stop.

## Deploy it

The `Dockerfile` packs the screen and the API into one container, which runs on Vercel:

```
vercel deploy --prod
```

## Test it

```
cd api && ./mvnw test
cd web && npm test
```

## How it works

1. The API supplies the day's forecast, the limit and the groups of devices. On Austin days, `DemandModel` estimates the forecast from the temperature.
2. `EventAdvisor` suggests an event. It starts with the groups people notice least, adds more only if needed, and picks the quickest return that stays under the limit.
3. The operator can change the plan. Each change asks the API for a new preview.
4. The operator approves it. The API works the plan out again before accepting it, and refuses any plan that goes over the limit.

Each address takes `?day=demo`, `?day=today` or a past date such as `?day=2023-08-17`. Without one, it uses the demo day.

| Address | What it does |
|---|---|
| `GET /api/day` | Forecast, limit, device groups and the suggested plan |
| `POST /api/plans/preview` | Shows what a plan would do, and changes nothing |
| `POST /api/events` | Approves a plan. 422 if it goes over the limit |

## Where to start reading

1. `api/src/test/java/com/evenload/api/grid/EventPlannerTest.java`: the rules, in plain sentences
2. `api/src/main/java/com/evenload/api/grid/EventPlanner.java`: the calculation behind the blue line
3. `EventAdvisor.java`, next to it: how the suggestion is chosen
4. `EventService.java` and `web/EvenloadController.java`: approval and the API
5. `AustinWeather.java`, `DemandModel.java` and `Days.java`, in `austin`: real weather, and the demand estimated from it
6. `web/src/App.tsx`, `web/src/Planner.tsx`, then `web/src/LoadChart.tsx`: the screen

## Simplifications

- Demand on Austin days is an estimate from temperature, not Austin Energy's real load. Weekends and holidays count like any other day.
- Heating adds to demand in cold weather, but there are no heating devices to turn down, so freezes aren't really covered.
- The API stores nothing. An approved event is kept in the visitor's own browser, so everyone has their own.
- There's no sign-in, and no real devices are contacted.
- The share of devices taking part is a fixed estimate for each group.
