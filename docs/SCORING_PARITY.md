# iOS scoring contract and Phase 2 parity tests

Read-only analysis dated 15 November 2026, rechecked for the Phase 2 implementation.
Sources are in the sibling iOS repository:

- `WeatherActivities/Domain/GetActivityRecommendationsUseCase.swift`
- `WeatherActivities/Domain/Models/{ActivityType,ForecastDay}.swift`
- `WeatherActivities/Core/Constants.swift`
- `WeatherActivitiesTests/ActivityRecommendations/GetActivityRecommendationsUseCaseTests.swift`
- `WeatherActivitiesTests/ActivityRecommendations/ForecastSuccess.json`

## Selection, absence and ordering

1. Fetch the forecast and check cancellation.
2. Take the first **seven entries in repository order**, before scoring or
   sorting. Do not sort all days before taking seven.
3. Empty input produces an empty recommendation list.
4. Score each of the four activities independently. Missing required inputs
   exclude that day for that activity; they are not replaced with zero.
5. Choose the highest score, then lexicographically earliest ISO date string.
   For equal score and equal date, retain original input order (stable sort).
6. If an activity has no eligible day, return score `0`, best day `""`, and
   `"Not enough weather data available."`. With a nonempty forecast, always
   return all four activities, even when every day is ineligible.
7. Sort recommendations by descending score, then ascending **Swift raw value**.
   The equal-score order is `indoorSightseeing`, `outdoorSightseeing`, `skiing`,
   `surfing`. Do not use Kotlin enum declaration order or localized titles.

A valid day scoring zero still has a best day and its ordinary explanation.
It must be distinguished from an activity with no eligible day.

All final integer scores are clamped to `[0, 100]`. No rounding is performed.
Storm means weather code in `95..99`, inclusive; an absent code is not stormy.
Missing rain probability acts as `0`. Minimum temperature is carried in the
model but does not affect scoring. Input units must remain Celsius, millimetres
of precipitation, centimetres of snowfall and km/h of wind (the iOS requests
use Open-Meteo's default units).

## Exact contributions and boundaries

Let `T` = maximum temperature, `P` = precipitation sum, `S` = snowfall sum,
`W` = maximum wind, `R` = maximum rain probability, `storm` as defined above.
Branches in each row are evaluated from left to right.

| Activity | Required inputs | Calculation before clamping |
| --- | --- | --- |
| Skiing | S, T, W | Snow + temperature + wind − storm penalty |
| Surfing | T, P, W | Wind + temperature + precipitation − storm penalty |
| Outdoor sightseeing | T, P, W | 35 + temperature + precipitation + wind − rain penalty − storm penalty |
| Indoor sightseeing | T, P, W | 45 + precipitation + wind + temperature + storm bonus |

| Activity / factor | Exact rule |
| --- | --- |
| Skiing / snow | S >= 5 → 65; else S > 0 → 35; else 5 |
| Skiing / temperature | T <= 2 → 20; else T <= 6 → 10; else 0 |
| Skiing / wind | W <= 25 → 15; else W <= 40 → 5; else 0 |
| Skiing / storm | Subtract 20 |
| Surfing / wind | 10 <= W <= 30 → 50; else W < 45 → 20; else 0 |
| Surfing / temperature | T >= 15 → 25; else T >= 8 → 10; else 0 |
| Surfing / precipitation | P < 5 → 25; else 0 |
| Surfing / storm | Subtract 60 |
| Outdoor / temperature | 10 <= T <= 25 → 30; else 5 <= T <= 30 → 15; else 0 |
| Outdoor / precipitation | P < 1 → 25; else P < 5 → 10; else 0 |
| Outdoor / wind | W < 20 → 10; else W < 40 → 5; else 0 |
| Outdoor / rain probability | R >= 70 → subtract 10; otherwise 0 |
| Outdoor / storm | Subtract 35 |
| Indoor / precipitation | P >= 10 → 30; else P >= 3 → 20; else 5 |
| Indoor / wind | W >= 35 → 15; else 0 |
| Indoor / temperature | T < 5 or T > 30 → 15; else 0 |
| Indoor / storm | Add 15 |

Do not add new validation, normalization, weights or safety rules during the
port. Surfing remains a weather-only estimate without wave or coastal data.

## Explanation selection

Phase 2 returns these English strings verbatim, preserving the iOS domain
contract and condition priority without importing Android resource types.

- No eligible day: `Not enough weather data available.`
- Skiing: S < 1 → `Little new snow expected. Check resort conditions.`;
  otherwise `Snow is forecast. Check local ski conditions.`
- Surfing: storm → `Stormy weather expected. Wave conditions are unknown.`;
  otherwise `Weather-only estimate. Wave conditions are unknown.`
- Outdoor, first match: P >= 5 → `Rain may affect outdoor activities.`;
  W >= 40 → `Strong winds may affect outdoor activities.`;
  T < 5 or T > 30 → `Temperatures may be uncomfortable outdoors.`;
  otherwise `Good weather for outdoor sightseeing.`
- Indoor, first match: P >= 3 → `Rain makes indoor activities a good choice.`;
  W >= 35 → `Windy weather favours indoor activities.`;
  otherwise `A good alternative to outdoor activities.`

## Existing fixtures and implemented tests

The XCTest `makeDay` defaults are date `2026-11-15`, T=20, minimum T=15,
P=0, R=0, S=0, W=10, code=0. Tests override individual values.

| Existing fixture | Explicit XCTest assertion | Full ordered scores derived by inspecting the Swift rules |
| --- | --- | --- |
| Snowy: T=-2, S=10, W=10 | Skiing ranks first | Skiing 100; surfing 75; outdoor 70; indoor 65 |
| Rainy: T=12, P=15, R=95, W=10 | Indoor ranks first | Indoor 75; outdoor 65; surfing 60; skiing 20 |
| Clear: T=20, P=0, W=8 | Outdoor ranks first | Outdoor 100; surfing 70; indoor 50; skiing 20 |
| Default day | Four scores in descending order | Outdoor 100; surfing 100; indoor 50; skiing 20 |
| Same default weather on Nov 17 then Nov 15 | Outdoor chooses Nov 15 | Every activity chooses Nov 15 |
| Empty forecast | Empty output | No recommendations |
| All weather fields absent | Four zeros and empty best days | Indoor, outdoor, skiing, surfing; each 0, date `""` |
| `ForecastSuccess.json`: T=12.5, min=6.2, P=3, R=60, S=0, W=18, code=61 | Used for service/repository tests | Outdoor 85; surfing 85; indoor 65; skiing 20; all Nov 15 |

The full score columns are **independently derived expectations**, now asserted
by the Android JUnit suite, not outputs from running Swift tests in this task.
The existing iOS tests do not assert every numeric score,
storm boundary, seven-day limit or activity tie. Their empty generated example
and performance tests do not add behavioral coverage.

`GetActivityRecommendationsUseCaseTest` ports the Swift test inputs and asserts
complete ordered recommendations, including scores, dates and explanations.
The `ForecastSuccess.json` values are transcribed into a ForecastDay fixture
with a source comment; this avoids adding a JSON dependency or implementing
DTO mapping during Phase 2. Android tests never read the iOS folder.

Additional coverage checks required-field absence per activity, optional-field
defaults, a valid zero score versus no eligible day, every scoring threshold
just below, at and above its boundary, storm codes 94 through 100, clamping,
unsorted tied dates, duplicate tied dates, raw-value activity ties, inclusion of
the seventh day and exclusion of an eighth high-scoring day. Tests also cover
policy/coordinate/time-zone forwarding, repository failure and cancellation,
post-fetch cancellation checking and explanation priority.

Verification: **48 JUnit tests executed, 48 passed, zero failures, errors or
skipped tests**, confirmed from the generated JUnit XML. Several tests contain
multiple explicit boundary rows; those rows are not extra JUnit test methods.
Debug build and lint passed. Phase 3 subsequently added DTO mapping and local HTTP
tests without changing these 48 tests or the scoring implementation. The new
AppContainerTest decodes the copied ForecastSuccess.json through Retrofit and
the repository, then verifies the same ordered scores and dates end to end.
