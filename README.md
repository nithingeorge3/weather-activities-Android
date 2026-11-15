# Weather Activities

A native Android app that recommends activities for a selected city using the next seven days of weather forecasts.

## Overview

Weather Activities is a Kotlin and Jetpack Compose learning project based on the
existing iOS application. Search for a city, select a matching location, and
compare four activities ranked by weather suitability: **skiing, surfing,
outdoor sightseeing and indoor sightseeing**.

Each recommendation includes a score out of 100, a recommended day and a short
explanation. Open-Meteo provides city search and weather data; Room stores recent
forecasts for a limited offline fallback. The application is complete, with
implementation history retained in [Development Notes](#development-notes).

Repository: [nithingeorge3/weather-activities-Android](https://github.com/nithingeorge3/weather-activities-Android) (private).

## Features

- Explicit city search using the Search button or keyboard action, with trimmed
  input, a two-character minimum and up to ten results showing region and country.
- City selection that preserves coordinates, time zone and display details.
- Seven-day forecasts and four ranked activity recommendations with scores,
  explanations and best-day selection.
- Loading, results, empty and error states, with retry actions.
- Pull-to-refresh and an accessible Refresh button. Existing recommendations
  remain visible during refresh and after a refresh failure.
- Toolbar and system Back navigation that preserve the search query and results.
- Cancellation and stale-response protection for superseded requests.
- Light/dark themes, screen previews, accessibility semantics and stable UI test tags.
- Persistent forecast caching with a six-hour lifetime and network-first loading.

## Tech Stack

| Area | Implementation |
| --- | --- |
| Language and UI | Kotlin 2.2.10, Jetpack Compose, Material 3; Compose BOM 2025.11.00 |
| Presentation | AndroidX ViewModel, StateFlow, lifecycle-aware state collection, Navigation Compose 2.9.5 |
| Architecture | MVVM with lightweight Clean Architecture and manual dependency injection |
| Concurrency | Kotlin Coroutines 1.10.2 and suspending repository/service functions |
| Networking | Retrofit 3.0.0, OkHttp 4.12.0 and kotlinx.serialization JSON 1.9.0 |
| Persistence | Room 2.8.5 with KSP 2.3.14; exported database schema |
| Testing | JUnit 4.13.2, kotlinx-coroutines-test, MockWebServer, Compose UI tests and AndroidJUnitRunner |
| Build | Gradle 9.4.1, Android Gradle Plugin 9.2.1 and Gradle Kotlin DSL |

Versions are pinned in the [version catalog](gradle/libs.versions.toml), not
presented as the newest releases. AGP supplies built-in Kotlin; there is no
separate `org.jetbrains.kotlin.android` plugin. The Compose and serialization
compiler plugins match Kotlin, while the Compose BOM aligns UI libraries.
See the official [AGP compatibility table](https://developer.android.com/build/releases/agp-9-2-0-release-notes),
[built-in Kotlin guide](https://developer.android.com/build/migrate-to-built-in-kotlin)
and [Compose compiler setup](https://developer.android.com/develop/ui/compose/compiler).

## Architecture

One `app` module contains Presentation, Domain, Data, Networking and Persistence
layers. The namespace and application ID are `com.example.weatheractivities`.
The diagram shows the runtime request flow; `AppContainer` supplies the concrete
implementations of the repository interfaces.

```mermaid
flowchart TD
    UI["Jetpack Compose"] --> VM["ViewModels / StateFlow"]
    VM --> UC["Use Cases"]
    UC --> RI["Repository Interfaces"]
    subgraph DATA["Repository Implementations"]
        CR["RemoteCityRepository"]
        WR["WeatherRepository implementation<br/>(RemoteWeatherRepository)"]
    end
    RI -->|implemented by| CR
    RI -->|implemented by| WR
    CR --> HTTP["Retrofit / OkHttp"]
    WR --> HTTP
    HTTP --> API["Open-Meteo APIs"]
    WR -->|ForecastCache| CACHE["Room ForecastCacheStore"]
    CACHE --> DB["Room Database"]
```

Packages under `app/src/main/java/com/example/weatheractivities/`:

```text
presentation/
├── citysearch/          # Screen, ViewModel, state and presentation mapping
├── recommendations/     # Screen, ViewModel, navigation and presentation mapping
└── theme/               # Material 3 light/dark themes
domain/
├── model/               # City, ForecastDay, ActivityType, recommendations, load policy
├── repository/          # CityRepository and WeatherRepository interfaces
└── usecase/             # SearchCitiesUseCase and GetActivityRecommendationsUseCase
data/
├── dto/                 # API payload models
├── mapper/              # DTO-to-domain conversion
└── repository/          # Repository implementations
networking/              # Retrofit services and shared OkHttp configuration
persistence/             # Cache contract, Room store, entity, DAO and database
core/                    # Reserved for small shared technical utilities
di/                      # AppContainer and manual composition
```

### Architecture Decisions

- **Presentation:** Composable screens render immutable state and forward user
  actions. Routes collect `StateFlow` with `collectAsStateWithLifecycle`.
  ViewModels own private `MutableStateFlow` and run work in `viewModelScope`.
- **Domain:** Plain Kotlin models, repository interfaces and use cases own search
  validation and scoring. Domain has no Android, Retrofit, Room or resource dependency.
- **Data and networking:** Repositories map DTOs into domain values. Injectable
  services share an OkHttp client across the two Open-Meteo Retrofit hosts.
- **Persistence:** `RemoteWeatherRepository` implements the existing
  `WeatherRepository` contract and receives a `ForecastCache`. The production
  cache is `ForecastCacheStore`; Room entities stay inside persistence.
- **Composition and lifecycle:** `WeatherActivitiesApplication` lazily owns
  `AppContainer`. Constructor injection and ViewModel factories connect the real
  services, repositories and use cases. Each navigation entry owns its ViewModel;
  Back retains search state and clears the recommendations ViewModel.
- **Cancellation:** Cancellation is rethrown rather than displayed as an error.
  Cancellation checks and request versions prevent late results from replacing
  newer state, including when a dependency completes after cancellation.
- **Presentation text:** UI strings use Android resources. Domain dates remain
  ISO date strings and are formatted for display without shifting the calendar
  day. English domain explanations deliberately match the iOS scoring contract.

### Data Flow

**City search:** Search action → `CitySearchViewModel` → `SearchCitiesUseCase` →
`CityRepository` / `RemoteCityRepository` → `CityService` → geocoding API.

**Recommendations:** Selected city → typed navigation arguments →
`ActivityRecommendationsViewModel` → `GetActivityRecommendationsUseCase` →
`WeatherRepository` / `RemoteWeatherRepository` → `ForecastService` → forecast API.

**Forecast cache:** `RemoteWeatherRepository` → `ForecastCache` →
`ForecastCacheStore` → `CachedForecastDao` → `ForecastDatabase`.

Responses flow through **DTO → domain model → presentation model → Compose**.
A regular forecast request tries the network first and may read a valid cache
when that request fails. Refresh always requests network data and reports failure.

## Build and Run

Requirements:

- Android Studio compatible with AGP 9.2.1.
- JDK 25 available to Gradle, matching the checked-in
  [daemon JVM criteria](gradle/gradle-daemon-jvm.properties). Verification used
  Android Studio's JDK 25 runtime; Java/Kotlin bytecode targets Java 17.
- SDK packages `platforms;android-36.1`, `build-tools;36.0.0` and `platform-tools`.
- An emulator or device running API 26 (Android 8) or newer. The app compiles
  against SDK 36.1 and targets API 36; runtime verification used API 36.

Open `weather-activities-Android` in Android Studio, configure the SDK through
`local.properties` (`sdk.dir`) or `ANDROID_HOME`, and sync Gradle. Select the
`app` run configuration and an emulator/device, then Run. The app opens to City
Search. No Open-Meteo API key is required for the public endpoints used here.

Run commands from the Android repository root. Configure `JAVA_HOME` for your
JDK; these optional environment variables keep build caches inside this project:

```sh
export GRADLE_USER_HOME="$PWD/.gradle-user-home"
export ANDROID_USER_HOME="$PWD/.android-user-home"
./gradlew --no-daemon -Pkotlin.compiler.execution.strategy=in-process \
  :app:assembleDebug :app:lintDebug
```

Windows uses `gradlew.bat`. The first build needs network access to Gradle,
Google Maven and Maven Central. The Gradle wrapper pins its distribution and
checksum. The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
Local SDK settings, caches, generated outputs and signing material are excluded
by [.gitignore](.gitignore).

Light/dark previews are provided in
[CitySearchPreviews.kt](app/src/main/java/com/example/weatheractivities/presentation/citysearch/CitySearchPreviews.kt)
and [ActivityRecommendationsPreviews.kt](app/src/main/java/com/example/weatheractivities/presentation/recommendations/ActivityRecommendationsPreviews.kt).

## Testing

Run JVM unit tests without an emulator:

```sh
./gradlew :app:testDebugUnitTest
```

With an emulator/device connected, run all Compose UI and Room instrumentation tests:

```sh
./gradlew :app:connectedDebugAndroidTest
```

To run only the Compose UI tests:

```sh
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.package=com.example.weatheractivities.presentation.citysearch,com.example.weatheractivities.presentation.recommendations
```

To run only the Room instrumentation tests:

```sh
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.weatheractivities.persistence.ForecastCacheStoreTest
```

Both device suites live in `app/src/androidTest`; `:app:assembleDebugAndroidTest`
builds their APK without running tests. See Android's
[command-line testing guide](https://developer.android.com/studio/test/command-line)
for runner filtering.

The **latest completed verification, on 15 November 2026**, recorded:

| Check | Verified result |
| --- | --- |
| JVM unit tests | **204 executed and passed** |
| Compose UI tests | **39 executed and passed** |
| Room instrumentation tests | **15 executed and passed** |
| Combined device suite | **54 executed and passed**, on an API 36 emulator |
| Failures, errors and skipped tests | **0** across both JVM and device suites |
| Debug APK and instrumentation APK builds | Passed |
| Android lint | Passed: **0 errors, 17 existing version advisories** |

Counts come from generated JUnit XML; rows within table-driven tests are not
counted as separate tests. These are the completed implementation results, not a
new test run for this documentation update.

The verified scope includes search validation, HTTP request/response handling,
DTO mapping, scoring fixtures and boundaries, missing data, ordering and ties,
ViewModel states, cancellation and stale responses, navigation and retained
search state, refresh success/failure, and localized network errors. Compose tests
cover screen states, interactions, light/dark scenarios, large text, short
viewports and accessibility semantics. Cache tests cover save/load/update,
coordinate/time-zone isolation, expiry boundaries, corrupt data, storage failures
and cancellation.

Automated tests use fakes, controlled coroutine dispatchers, fixed clocks and
local MockWebServer instances; they do not call live Open-Meteo. Room tests use
isolated in-memory databases, plus one isolated disk close/reopen test. Scoring
parity uses copied iOS fixtures and independently calculated expected values;
Swift tests were not run as part of Android verification.

Separate live emulator acceptance covered London search → selection →
recommendations → refresh → Back, offline cache fallback, uncached-city failure,
refresh failure retaining results, online recovery, cache updates and persistence
across process restart. Appearance checks covered light/dark themes, rotation,
200% font scale and compact/tablet display overrides. This does not establish
physical-device or older-Android compatibility, or complete manual TalkBack coverage.

Generated reports are under `app/build/reports/tests/testDebugUnitTest/`,
`app/build/reports/androidTests/connected/debug/` and
`app/build/reports/lint-results-debug.html`. JUnit XML is under
`app/build/test-results/testDebugUnitTest/` and
`app/build/outputs/androidTest-results/connected/debug/`. Reports and acceptance
captures are local build outputs, not files included in a fresh clone.
See the [JVM test notes](app/src/test/README.md),
[device test notes](app/src/androidTest/README.md) and linked development reports
for detailed evidence and test inventories.

## API Usage

Two public Open-Meteo endpoints are used:

| API | Request and behavior |
| --- | --- |
| [Geocoding API](https://open-meteo.com/en/docs/geocoding-api) | `https://geocoding-api.open-meteo.com/v1/search` with the trimmed `name`, `count=10` and `language=en`; returns city details, coordinates and optional time zone. |
| [Forecast API](https://open-meteo.com/en/docs) | `https://api.open-meteo.com/v1/forecast` with selected coordinates, `forecast_days=7` and the city's `timezone`, using `auto` when absent. |

Daily fields are `temperature_2m_max`, `temperature_2m_min`, `precipitation_sum`,
`precipitation_probability_max`, `snowfall_sum`, `wind_speed_10m_max` and
`weather_code`. Scoring uses Celsius, millimetres of precipitation, centimetres
of snowfall and kilometres per hour of wind, matching the API defaults.
Minimum temperature is retained in the model but is not used by the scorer.

Mapping preserves missing individual measurements and rejects inconsistent daily
array lengths. HTTP, decoding and transport errors reach the repository's cache
policy and presentation error handling; cancellation always propagates. Requests
start on explicit user actions, not on every keystroke. The app does not add a
background polling service or an automatic retry loop.

## Activity Recommendation Logic

The deterministic scoring rules preserve the iOS implementation's weights,
boundaries, missing-data handling, explanation priority and tie-breaking behavior.

| Activity | Main factors |
| --- | --- |
| Skiing | Snowfall, maximum temperature, wind and storm penalties |
| Surfing | Wind, maximum temperature, precipitation and storm penalties |
| Outdoor sightseeing | Comfortable temperature, precipitation, wind, rain probability and storms |
| Indoor sightseeing | Rain, strong wind, extreme temperature and storms |

The use case considers the **first seven forecast entries in repository order**,
then scores eligible days for each activity and clamps the final integer score
to **0–100**. It selects the highest score, breaking ties by the earlier ISO date;
identical dates and scores preserve input order.

Recommendations sort by descending score. Equal scores sort by the original
activity raw string: `indoorSightseeing`, `outdoorSightseeing`, `skiing`, `surfing`.
They do not sort by enum declaration order or translated display title.

A day missing an activity's required inputs is excluded for that activity.
Missing optional precipitation probability defaults to zero; a missing weather
code does not imply a storm. An empty forecast produces an empty recommendation
list. A nonempty forecast produces all four activities; an activity with no
eligible day has score zero, no recommended day and an insufficient-data
explanation. A valid day scoring zero still has a recommended day.

The scores are explainable weather heuristics, not scientifically validated
activity or safety ratings. See [Scoring rules and iOS parity](docs/SCORING_PARITY.md)
for exact calculations, thresholds and fixture expectations.

## Persistence and Offline Support

`ForecastCacheStore` implements `ForecastCache` using a single Room entity,
`CachedForecastEntity`. `CachedForecastDao` loads entries and atomically upserts
a forecast payload and fetch timestamp. `ForecastDatabase` uses schema version 1;
the exported schema is tracked in [app/schemas](app/schemas).

- **Network first:** Both `REGULAR` and `REFRESH` request fresh network data, even
  when a usable cache exists. Successful nonempty forecasts update Room.
- **Six-hour lifetime:** A fallback entry must be nonempty and aged from zero to
  six hours inclusive, measured from its fetch timestamp. Future-dated, expired,
  missing or corrupt entries are not usable.
- **Regular fallback:** If a regular network request fails, a valid entry for the
  exact coordinates and time zone may be returned. If storage is unavailable or
  no valid entry exists, the original network error propagates.
- **Forced refresh:** Refresh never returns cached data after failure. The
  recommendations screen retains its existing rows and shows the refresh error.
- **Best-effort persistence:** Ordinary cache save failures do not hide valid
  network results. Room initialization is lazy, so database failures do not block
  startup or city search. Cache work runs off the main thread.
- **Explicit exceptions:** Cancellation and inconsistent forecast-array lengths
  propagate without fallback. An empty successful response stays empty and does
  not overwrite the cache or trigger fallback.

Cache keys preserve exact coordinate bit patterns and time-zone identity; an
absent time zone maps to `auto`. Updating one city replaces its entry without
changing another city's forecast. Expired entries are ignored, not automatically
evicted; a later successful forecast replaces them. There is no complex migration
handling or destructive database recovery.

Forecasts survive process restart, but city search and selected-city restoration
are not persisted as an offline catalog. Offline access requires a known city
and a matching fresh cache. The acceptance test reacquired the city through online
search after restart, then disabled networking before loading its cached forecast.

## Assumptions and Limitations

- City search requires connectivity; full offline browsing is not supported.
- Selected-city process-death restoration is deferred. Back navigation and
  configuration changes retain search state, but that is not durable persistence.
- Network-first fallback can wait for the existing 30-second HTTP deadline.
  The UI does not display a cache-age badge.
- Physical-device testing was not performed, and older Android versions were
  not tested despite the API 26 minimum. Tablet checks used emulator display overrides.
- Automated accessibility semantics checks passed; manual TalkBack speech and
  complete traversal verification remain outstanding.
- Scores describe relative weather suitability, not activity availability.
  New snowfall does not establish snow cover, resort opening or slope safety.
- Surfing uses weather only; wave height, swell and coastal suitability are not
  assessed. The [Marine API](https://open-meteo.com/en/docs/marine-weather-api)
  is a possible future input, not part of the current implementation.
- Geocoding requests English results and domain explanations remain in English.
  Resource-based UI strings and localized dates do not imply complete translation.
- Additional country/region filtering, a persisted city list and proactive offline
  loading are outside the implemented scope.

## Trade-offs

- **Single app module:** Package boundaries keep responsibilities clear without
  adding module build configuration to a small learning application.
- **Manual dependency injection:** `AppContainer` and constructor injection make
  dependencies visible and replaceable in tests without a DI framework.
- **Explicit Search button:** Predictable submission limits unnecessary API calls;
  autocomplete and debouncing are deferred.
- **Lightweight Clean Architecture:** Plain use cases and repository interfaces
  isolate business rules without generic base ViewModels or extra use-case wrappers.
- **Deterministic scoring:** Simple documented rules support explanation and
  cross-platform parity; they are not a prediction model trained on activity outcomes.
- **Limited Room persistence:** One entity and a six-hour cache provide useful
  fallback without an offline synchronization system. Migration planning is deferred
  until the stored schema needs to evolve.
- **Focused testing:** Deterministic unit tests, Compose interactions/semantics,
  real Room tests and separate live acceptance cover the main risks. No measured
  coverage percentage or exhaustive device compatibility is claimed.
- **Configuration:** Public endpoints and pinned dependencies keep setup small;
  separate environment configurations are unnecessary for the current app.

## Production Readiness

The completed learning application is not presented as a production release.
Before wider distribution, remaining work would include:

- Physical-device and older-API coverage, complete TalkBack verification, and
  broader localization and accessibility review.
- CI builds/tests/lint, release signing and distribution checks, dependency review,
  and performance/coverage measurements appropriate to the product's risks.
- Durable selected-city restoration, explicit cache management and schema
  migrations if the persistence model changes.
- Privacy-conscious crash reporting and diagnostics, plus API usage and licensing
  review for the intended distribution model.
- Secure handling of any future credentials and environment configuration if
  additional services are introduced; no server-side secrets embedded in the app.

## Cross-Platform Delivery

Android reproduces the iOS application's responsibilities and business behavior
using native Android conventions. Compose and ViewModel/StateFlow replace SwiftUI
and observable ViewModels; Retrofit/OkHttp replace URLSession; Room replaces
SwiftData for the forecast cache. Both implementations use manual composition,
repository contracts and independently testable scoring.

The implementation is not a line-by-line Swift translation. Repository interfaces
live in Android's domain layer, and DTO mapping stays in data. The same API fields,
scoring fixtures, cache lifetime and refresh policies provide parity. There is no
shared runtime or Kotlin Multiplatform dependency; shared domain code could be
considered only if the application grows enough to justify it.

Practical language equivalents retained from the implementation notes:

| Swift concept | Kotlin / Android equivalent |
| --- | --- |
| `struct` with `let` | `data class` with `val`, generated equality and `copy()`. Kotlin data classes are reference types and copies are shallow; these domain models hold immutable values. |
| String-backed `enum`, `allCases` | `enum class`, explicit `rawValue` and `entries`; raw strings preserve scoring tie order. |
| Enum with associated values | A `sealed interface` with `data object` and `data class` variants models UI states and their payloads. |
| `protocol` | `interface`, passed through constructors; real implementations and test fakes share the contract. |
| Optional, `guard let`, `??` | Nullable `T?`, safe access `?.`, and Elvis operator `?:`; required missing inputs exclude a scoring candidate. |
| `async throws` / `await` | `suspend fun` called from a coroutine; exceptions propagate without a `throws` declaration. Suspension alone does not switch threads. |
| `prefix`, `compactMap`, `sorted`, `.first` | `take`, `mapNotNull`, `sortedWith`, `firstOrNull`; explicit comparators preserve ordering and ties. |
| SwiftUI views, stacks and modifiers | `@Composable` functions, `Column`/`Row` and ordered `Modifier` chains; observed state can trigger recomposition. |
| `@ViewBuilder`, `#Preview` | Composable lambda parameters and `@Preview`, including light/dark variants. |
| `@main App`, dependency container | Manifest launcher Activity, `setContent`, Application and `AppContainer`. |
| Observable ViewModel / `@MainActor` | AndroidX ViewModel, StateFlow and lifecycle-aware collection; these are not direct equivalents of actor isolation. |
| String catalog / Swift Package Manager | Android string resources / Gradle Kotlin DSL and the version catalog. |

Kotlin also uses named/default arguments, trailing lambdas and top-level
functions. `:` introduces inheritance, `override` replaces an inherited member,
`Unit` is similar to Swift `Void`, and `dp` expresses density-independent layout
units. `val` prevents reassignment, not mutation of an object it references.
`when` expresses scoring branches and `coerceIn` applies the final score bounds.

The sibling `weather-activities-ios` project remains a strictly read-only reference.
Android builds and tests are self-contained and do not require that checkout;
[copied fixture provenance](app/src/test/resources/fixtures/README.md) is documented.

## AI Usage Disclosure

AI assistance was used during Android implementation, including architecture and
Swift-to-Kotlin adaptation, networking and persistence, ViewModels and Compose UI,
test design and regression checks, code review, and documentation. The work was
not implemented entirely manually.

The verification results above come from executed builds, automated tests and
emulator acceptance checks. AI assistance does not establish correctness by
itself, and the documented testing limitations remain applicable.

## Data Attribution

Weather and geocoding data are provided by [Open-Meteo](https://open-meteo.com/).
See the [Geocoding API](https://open-meteo.com/en/docs/geocoding-api),
[Forecast API](https://open-meteo.com/en/docs) and
[licensing and attribution requirements](https://open-meteo.com/en/license).

## Development Notes

The README describes the completed application. Existing reports under `docs/`
remain intact as historical records, including phase-specific inventories,
Swift/Kotlin explanations, decisions, verification results and known limitations
at the time. Earlier counts and deferred-work statements in those reports should
be read in that historical context.

- [Scoring rules and iOS parity](docs/SCORING_PARITY.md)
- [Networking and repositories](docs/PHASE_3_NETWORKING.md)
- [City Search UI](docs/PHASE_4_CITY_SEARCH.md)
- [Recommendations and navigation](docs/PHASE_5_RECOMMENDATIONS.md)
- [Integration testing and quality review](docs/PHASE_6_QUALITY.md)
- [Room persistence and offline verification](docs/PHASE_7_PERSISTENCE.md)

Run Android builds, generation and Git operations only in this Android repository.
Do not modify, stage or commit files from the neighboring iOS project.
