# Phase 3: Open-Meteo networking and repositories

Implemented and verified on 15 November 2026. Work stops at Phase 3.
The sibling iOS project was read only. The existing Android weather models,
WeatherRepository contract, scoring implementation, 48 scoring tests and Compose
shell are unchanged. No commits or pushes were made.

## Construction and dependency flow

```text
AppContainer
  ├─ OpenMeteoServices: one shared OkHttpClient, two Retrofit instances
  │    ├─ CityService → geocoding-api.open-meteo.com
  │    └─ ForecastService → api.open-meteo.com
  ├─ RemoteCityRepository → CityService → CityDto.toDomain()
  ├─ RemoteWeatherRepository → ForecastService → ForecastResponseDto.toDomain()
  ├─ SearchCitiesUseCase → CityRepository
  └─ GetActivityRecommendationsUseCase → WeatherRepository (unchanged)
```

The service interfaces keep Retrofit response types out of repositories and
make fakes straightforward. Internal annotated APIs express HTTP requests;
their small implementations validate responses and return DTOs. Repositories
map DTOs into domain values. Domain has no Retrofit, serialization or Android
imports. One app module and the existing packages are sufficient.

AppContainer uses constructor injection. Its default constructor builds the
production services; tests inject either services or OpenMeteoServices with
local base URLs and an OkHttpClient. No Hilt, Dagger, service locator or factory
hierarchy is needed. Construction sends no requests. Application lifetime and
ViewModel wiring belong to Phase 4; Compose was not changed.

## Why these libraries

Retrofit provides declarative endpoints, query encoding and cancellable suspend
calls. OkHttp supplies transport and connection pooling. Kotlin serialization
generates typed DTO serializers using the existing Kotlin compiler version.
MockWebServer tests the real converter and HTTP contract against local sockets.

The catalog pins Retrofit/converter 3.0.0, OkHttp/MockWebServer 4.12.0 and
kotlinx.serialization JSON 1.9.0. The serialization compiler plugin matches the
existing Kotlin 2.2.10 toolchain. These are compatible pins, not a toolchain
upgrade: [Retrofit 3.0.0 uses OkHttp 4.12](https://raw.githubusercontent.com/square/retrofit/3.0.0/CHANGELOG.md),
its [serialization converter](https://raw.githubusercontent.com/square/retrofit/3.0.0/retrofit-converters/kotlinx-serialization/README.md)
is first-party, and [serialization 1.9.0 targets Kotlin 2.2](https://github.com/Kotlin/kotlinx.serialization/releases/tag/v1.9.0).
MockWebServer is test-only. No unrelated dependencies were added.

## iOS API and mapping contract

Reference files are CityServices.swift, ForecastService.swift, HTTPClient.swift,
CityDTO.swift, ForecastResponseDTO.swift, CityDomain.swift, CityRepository.swift,
WeatherRepository.swift, SearchCitiesUseCase.swift and their existing tests.

| Concern | Android behavior verified against iOS |
| --- | --- |
| Geocoding request | GET https://geocoding-api.open-meteo.com/v1/search with name, count=10, language=en; query is URL-encoded |
| Search validation | Trim surrounding whitespace/newlines; reject fewer than two characters; preserve case and internal spaces |
| Character counting | JVM character-boundary iteration avoids counting UTF-16 surrogate halves or combining accents as separate characters; Unicode segmentation follows the platform runtime |
| City response | Missing, null or empty results becomes an empty list; required id/name/coordinates must decode |
| City mapping | Preserve id/name/coordinates/order/duplicates; absent country becomes an empty string, admin1 becomes nullable region, timezone becomes nullable timeZoneId |
| Forecast request | GET https://api.open-meteo.com/v1/forecast with latitude, longitude, daily, timezone, forecast_days=7 |
| Daily fields | temperature_2m_max, temperature_2m_min, precipitation_sum, precipitation_probability_max, snowfall_sum, wind_speed_10m_max, weather_code, in that order |
| Time zone | Forward the selected city's value; only null becomes auto. An empty string is forwarded, matching iOS |
| Forecast shape | daily and all eight arrays are required; time entries are strings, individual weather measurements may be null |
| Mapping | Check all seven weather array lengths against time before indexing; preserve order, ISO date strings, values, nulls and default API units |
| Empty forecast | All arrays empty is valid; an empty time array with nonempty weather arrays is inconsistent |
| Seven-day boundary | API requests seven days. Repository maps all returned rows; the unchanged recommendation use case still selects the first seven |
| Metadata | Ignore unknown response keys; do not substitute missing required keys or malformed values |

The three copied iOS JSON resources are byte-for-byte identical to their source
fixtures. Tests load the Android copies, never the iOS directory. The forecast
fixture produces ForecastDay("2026-11-15", 12.5, 6.2, 3.0, 60, 0.0, 18.0, 61).
An integration test decodes it through HTTP, maps it through the repository and
asserts independently expected ordered scores: outdoor 85, surfing 85, indoor
65, skiing 20; every best day is 2026-11-15. All 48 Phase 2 parity tests also pass.
Swift tests were not run as part of this task.

## Errors, cancellation and temporary load policies

| Situation | Result |
| --- | --- |
| Non-2xx HTTP response | HttpException retaining the status code |
| Successful response without a body, such as 204 | InvalidResponseException |
| Malformed JSON, missing required data, incompatible values or an empty 200 body | SerializationException propagates; never converted to empty results |
| Transport failure | IOException propagates |
| Inconsistent forecast arrays | InconsistentForecastDataException: "Weather forecast data is incomplete." |
| Coroutine cancellation | Cancellation propagates; Retrofit cancels the underlying OkHttp call |
| Cancellation after a service returns | Weather repository checks before mapping and again before returning |

No repository catches and hides failures. The default shared client has a
30-second total call timeout. No application retry framework is added.
Errors use platform/library exception types where appropriate; the future
presentation layer can translate them into UI state without receiving DTOs.

**REGULAR and REFRESH both fetch remote data on every call.** Neither saves
results nor falls back to previous results. Tests verify repeated calls and
failures after earlier success. Room caching and the iOS cache-age/fallback rules
remain Phase 7 work; there is no fake cache.

## Practical Swift-to-Kotlin notes

| Swift concept | Kotlin implementation |
| --- | --- |
| URLSession | OkHttp handles HTTP; Retrofit describes typed endpoints and adapts calls to suspend functions |
| HTTPClientProtocol | Injectable CityService/ForecastService interfaces plus an injectable OkHttpClient provide the needed seams without a second generic HTTP wrapper |
| Codable / Decodable and CodingKeys | @Serializable DTO data classes and @SerialName field names; the compiler generates serializers |
| JSONDecoder | A configured Json instance is passed to Retrofit's converter. ignoreUnknownKeys permits API metadata; required fields remain required |
| DTO extension mapping | Top-level extension functions such as CityDto.toDomain() live in data.mapper; ?: supplies the absent-country default |
| Repository protocol implementation | A class declares : CityRepository or : WeatherRepository and receives its service in the constructor; override suspend fun implements the contract |
| try await networking | A suspend function is called directly from a coroutine. Exceptions propagate without a throws declaration; cancellation follows the coroutine into the HTTP call |

suspend does not itself choose a worker thread. Retrofit enqueues asynchronous
OkHttp calls, so repositories do not wrap the HTTP call in a blocking task or
an extra IO dispatcher. Small DTO mapping runs after the suspension completes.
The minimum search length uses character boundaries rather than String.length,
which counts UTF-16 code units. Nullable DTO properties also need default null
values when an absent key is valid, unlike required nullable array elements.

## File inventory

Paths below are relative to the Android project. No new package or module was
introduced. Under app/src/main/java/com/example/weatheractivities, created:

- domain/model/City.kt
- domain/repository/CityRepository.kt
- domain/usecase/SearchCitiesUseCase.kt
- data/dto/CityDto.kt, CitySearchResponseDto.kt, ForecastResponseDto.kt, DailyForecastDto.kt
- data/mapper/CityMapper.kt, ForecastMapper.kt
- data/repository/RemoteCityRepository.kt, RemoteWeatherRepository.kt
- networking/CityService.kt, ForecastService.kt, NetworkResponse.kt, OpenMeteoServices.kt
- di/AppContainer.kt

Under app/src/test/java/com/example/weatheractivities, created:

- TestFixtures.kt
- networking/CityServiceTest.kt, ForecastServiceTest.kt
- data/repository/CityRepositoryTest.kt, WeatherRepositoryTest.kt
- domain/usecase/SearchCitiesUseCaseTest.kt
- di/AppContainerTest.kt

Also created app/src/test/resources/fixtures/{CitySearchSuccess.json,
CitySearchEmpty.json,ForecastSuccess.json,README.md} and this document.

Modified build.gradle.kts, app/build.gradle.kts and gradle/libs.versions.toml for
the serialization plugin and networking/test libraries. Modified
app/src/main/AndroidManifest.xml to add INTERNET permission. Updated README.md,
docs/SCORING_PARITY.md, app/src/test/README.md and the existing README files in
domain/{model,repository,usecase}, data/{dto,mapper,repository}, domain, data,
networking and di to reflect the implemented phase.

## Verification and remaining work

The combined :app:assembleDebug :app:testDebugUnitTest :app:lintDebug invocation
passed in 17 seconds with the installed JDK 25 and Android SDK 36.1.

| JUnit class | Executed | Passed |
| --- | ---: | ---: |
| GetActivityRecommendationsUseCaseTest, unchanged Phase 2 | 48 | 48 |
| CityServiceTest | 15 | 15 |
| ForecastServiceTest | 16 | 16 |
| CityRepositoryTest | 8 | 8 |
| WeatherRepositoryTest | 16 | 16 |
| SearchCitiesUseCaseTest | 11 | 11 |
| AppContainerTest | 3 | 3 |
| New Phase 3 subtotal | 69 | 69 |
| Total | **117** | **117** |

There are zero failures, errors or skipped tests. Counts come from JUnit XML,
not source annotations; multiple cases inside one method count as one test.
Tests cover malformed data, nullable values, request parameters, both hosts,
short/long arrays, empty responses, policy behavior, error propagation and
underlying HTTP cancellation. All HTTP tests use local MockWebServer instances.

Debug APK: app/build/outputs/apk/debug/app-debug.apk.
JUnit HTML: app/build/reports/tests/testDebugUnitTest/index.html.
Lint HTML: app/build/reports/lint-results-debug.html.
Lint passed with zero errors and 16 advisory version-update warnings (12 before
Phase 3, four from the added dependency/plugin declarations); none are suppressed.

Integrity checks found no added, removed or modified iOS files across the 53-file
snapshot (excluding Git metadata and .DS_Store), and read-only Git status was
clean. Existing Android scoring sources, tests and presentation sources match
their pre-task hashes.

No unresolved Phase 3 build or test failures remain. Public API connectivity and
device/emulator behavior were not smoke-tested. The app still displays its
existing static shell. UI integration, Compose feature screens and Room/offline
support remain for later phases. No commits or pushes were made.
