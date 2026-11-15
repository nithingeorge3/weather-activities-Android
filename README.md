# Weather Activities for Android

A Kotlin and Jetpack Compose learning project based on the sibling iOS app.
**Phases 1–7 complete:** search for a city, select it, and view four ranked activity
recommendations with scores, explanations and best days. Pull-to-refresh keeps
existing recommendations visible, including when refresh fails. Back restores
the search query and results. Forecasts now persist in Room: regular loads can
fall back to a nonempty cache up to six hours old when networking fails. Refresh
always uses the network. See the Phase 7 verification report below for results.

## Workspace boundaries and initial inspection

On 15 November 2026 the existing Android folder was empty, including hidden
files, and was not a Git repository. There was no configuration to preserve.
This project was created inside that same folder. Phases 1–7 made no commits or
pushes. The final repository review initializes this Android folder as its own
Git repository and publishes it to the existing private repository:
[nithingeorge3/weather-activities-Android](https://github.com/nithingeorge3/weather-activities-Android).
Build outputs, local settings, signing material and credentials are excluded by
`.gitignore`; the Gradle wrapper, tests, Room schema and learning notes are tracked.

The sibling `weather-activities-ios` folder is a strictly read-only reference.
All Android sources, documentation, local settings and verification outputs
belong here. Never run formatting, generation, builds or Git write operations
inside the iOS folder as part of this project.

## What the iOS application does

The iOS app has one Xcode application target. SwiftUI views use `@Observable`,
`@MainActor` ViewModels and explicit idle/loading/results/empty/error states.
`DependencyContainer` builds each screen's dependencies manually.

| Responsibility | Existing iOS implementation | Android equivalent |
| --- | --- | --- |
| Entry and composition | `WeatherActivitiesApp`, `DependencyContainer` | `WeatherActivitiesApplication` owns `AppContainer`; `MainActivity` opens a two-destination NavHost |
| City presentation | `CitySearchView`, `CitySearchViewModel`, `CityRowViewData` | Composable screen, AndroidX ViewModel, StateFlow and row data |
| Recommendations | `ActivityRecommendationsView`, its ViewModel and row data | Composable screen, ViewModel, StateFlow and presentation mapper |
| Domain models | `CityDomain`, `ForecastDay`, `ActivityType`, `ActivityRecommendation` | Immutable Kotlin models and activity enum in `domain.model` |
| Domain operations | `SearchCitiesUseCase`, `GetActivityRecommendationsUseCase` | Constructor-injected Kotlin use cases with suspending entry points |
| Repository contracts | `CityRepositoryProtocol`, `WeatherRepositoryProtocol` (declared in Data files) | Interfaces in `domain.repository` |
| Data mapping | `CityRepository`, `WeatherRepository`; city mapping currently lives in a Domain file | Implementations and all DTO mapping in `data` |
| HTTP | `CityService`, `ForecastService`, DTOs, `URLSessionHTTPClient` | Retrofit/OkHttp services in `networking`; response DTOs in `data.dto` (Phase 3) |
| Cache | `ForecastCacheProtocol`, `ForecastCacheStore`, `CachedForecastEntity`, `WeatherPersistence` | Cache abstraction and Room implementation (Phase 7) |
| Strings and dates | `Localizable.xcstrings`, presentation date formatting | Android string resources and presentation-only date formatting |

Search trims whitespace, requires two characters, and runs on an explicit
Search action. The geocoding service requests up to ten English results.
Selecting a city passes its coordinates and optional time zone to the forecast
flow. The forecast service requests seven daily entries, passing `auto` when
the city time zone is absent.

The forecast repository rejects daily arrays of inconsistent lengths while
preserving null individual values. The use case ranks four activities and
selects each activity's best day. Domain dates remain ISO date strings;
localized dates, activity titles and `score/100` belong to presentation.

iOS already has a best-effort, network-first SwiftData cache. A regular request
can fall back to a nonempty cache aged between zero and six hours inclusive.
Cancellation and inconsistent forecast data propagate; forced refresh never
falls back to cache. Android now implements these rules through Room. Refresh
failure preserves displayed recommendations and shows the existing alert.
An unavailable database does not block startup or valid network results.

## Package structure and dependency direction

One `app` Gradle module keeps this small application approachable. Packages
provide boundaries without separate module build scripts or a DI framework.
The learning namespace and application ID are `com.example.weatheractivities`.

```text
weather-activities-Android/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/weatheractivities/
│       │   │   ├── MainActivity.kt
│       │   │   ├── WeatherActivitiesApplication.kt
│       │   │   ├── presentation/
│       │   │   │   ├── WeatherActivitiesApp.kt
│       │   │   │   ├── citysearch/          # Phase 4
│       │   │   │   ├── recommendations/     # Phase 5
│       │   │   │   └── theme/Theme.kt
│       │   │   ├── domain/                  # Weather and city domain
│       │   │   │   ├── model/
│       │   │   │   ├── repository/          # Interfaces
│       │   │   │   └── usecase/
│       │   │   ├── data/                    # Phase 3
│       │   │   │   ├── dto/
│       │   │   │   ├── mapper/
│       │   │   │   └── repository/          # Implementations
│       │   │   ├── networking/              # Phase 3: HTTP setup and services
│       │   │   ├── persistence/             # Phase 7: Room, DAO, entity, cache
│       │   │   ├── core/                    # Small shared technical utilities
│       │   │   └── di/                      # AppContainer
│       │   └── res/                         # Strings, themes, launcher drawable
│       ├── test/                           # JVM unit tests, starting in Phase 2
│       └── androidTest/                    # Search, recommendations and navigation tests
├── docs/                                   # Scoring parity and phase learning notes
├── gradle/libs.versions.toml
├── gradle/wrapper/
├── gradlew / gradlew.bat
├── settings.gradle.kts
└── build.gradle.kts
```

Directories reserved for later phases contain explanatory README files only.
Domain, data, networking, persistence and DI contain production implementations.

```mermaid
flowchart LR
    P[Presentation: Compose and ViewModels] --> U[Domain use cases]
    U --> I[Domain repository interfaces]
    D[Data repository implementations] -. implements .-> I
    D --> N[Networking: Retrofit services]
    N --> DTO[Data DTOs]
    D --> DTO
    D --> C[Persistence: cache and Room]
    DI[Manual composition root] --> P
    DI --> D
```

Domain depends only on Kotlin/JVM types and coroutine primitives.
UI does not call Retrofit or Room directly. Data mapping stays outside domain,
and Room entities never reach ViewModels. This corrects the small source-file
coupling in iOS while preserving its responsibilities and behavior.

`data.dto` holds API payload models, and `data.mapper` converts them into domain
models. Networking services use those DTOs at the HTTP boundary. Repository
interfaces live in `domain.repository`; their concrete implementations live in
`data.repository`. `core` is reserved for small technical utilities shared by
multiple features. Feature rules, scoring constants and UI state stay in their
own layers. Keep domain independent of Android-specific helpers in `core`.

Use constructor injection and plain classes. `AppContainer` constructs both
services, repositories and use cases and is owned lazily by the Application.
Each route gets its ViewModel from a factory, scoped to its navigation entry.
ViewModels own private `MutableStateFlow`, expose `StateFlow`, and launch work in
`viewModelScope`. Routes use `collectAsStateWithLifecycle`. Navigation Compose
owns the two-entry back stack and retains the search ViewModel while viewing
recommendations. No generic base ViewModel or universal result wrapper is needed.

## Phase 1: Swift and Kotlin learning notes

| Swift concept | Kotlin / Android concept |
| --- | --- |
| `@main App` and `WindowGroup` | Manifest launcher Activity and `setContent` |
| `struct SomeView: View` and `body` | `@Composable` function emitting UI; it can recompose when observed state changes |
| `VStack` and view modifiers | `Column` and an ordered `Modifier` chain |
| `@ViewBuilder` content closure | `content: @Composable () -> Unit` function parameter |
| `#Preview` | `@Preview` on a composable; light and dark variants are provided |
| `let` / `var` | `val` / `var`; `val` prevents reassignment, not mutation of the referenced object |
| Optional `Bundle?`-like values | Nullable types such as `Bundle?`; Kotlin normally requires explicit null handling |
| Swift argument labels and closures | Named/default arguments and trailing lambdas, used throughout the shell |
| `Localizable.xcstrings` | `strings.xml` plus `stringResource`; avoid user-facing string literals in UI code |
| Xcode project and Swift Package Manager | Gradle Kotlin DSL build files and the TOML dependency version catalog |

`class MainActivity : ComponentActivity()` uses `:` for inheritance and calls
the parent constructor with `()`. `override fun onCreate` replaces a superclass
method, and `super.onCreate` keeps Android lifecycle setup intact. Top-level
functions need no enclosing class. `private val` theme palettes are file-local.
`24.dp` is an extension property that creates a density-independent dimension.
`Unit` is Kotlin's no-meaningful-return-value type, similar to Swift `Void`.

Swift structs map to Kotlin `data class` values (generated equality,
copy and destructuring; prefer `val` properties), protocols map to
interfaces, and associated-value UI enums map naturally to sealed types.
Swift `async`/`await` maps to suspending functions and structured coroutines;
`suspend` alone does not select a background thread. AndroidX ViewModels survive
configuration changes, while StateFlow supplies observable state. Neither is
a direct replacement for Swift's `@MainActor` isolation guarantees.

## Phase 2: weather domain and Kotlin learning notes

Implemented in the existing packages:

- `domain/model/ForecastDay.kt`: immutable daily values; absent weather remains
  nullable. Dates remain ISO strings and minimum temperature is retained.
- `domain/model/ActivityType.kt`: four enum entries with explicit Swift-compatible
  raw strings for deterministic recommendation ties.
- `domain/model/ActivityRecommendation.kt`: score, date, explanation and activity
  identity, without Android resource IDs or presentation dependencies.
- `domain/model/ForecastLoadPolicy.kt`: `REGULAR` and `REFRESH`.
- `domain/repository/WeatherRepository.kt`: suspending forecast contract receiving
  coordinates, nullable time zone and the required load policy.
- `domain/usecase/GetActivityRecommendationsUseCase.kt`: constructor injection,
  cancellation check, seven-entry limit, per-activity scoring and stable ranking.
- `app/src/test/java/com/example/weatheractivities/domain/usecase/GetActivityRecommendationsUseCaseTest.kt`:
  fake-repository tests with literal expected scores and explanations.

| Swift | Kotlin used in Phase 2 |
| --- | --- |
| `struct` with `let` | `data class` with `val`, generated equality and `copy()`. Kotlin data classes are reference types; `copy()` is shallow. These models contain immutable scalar/string/enum values. |
| String-backed `enum`, `allCases` | `enum class`, explicit `rawValue` constructor property, and `entries`. Kotlin enum names use upper snake case; sorting uses the original raw strings. |
| `protocol` and `any Protocol` | `interface` and a constructor parameter of that interface type. The fake and future real repository implement the same contract. |
| Optional, `guard let`, `??` | Nullable `Double?`, `value ?: return null`, and `?:` defaults. `?.` safely accesses an optional winner. Missing required inputs exclude a candidate rather than supplying zero. |
| `async throws` / `await` | `suspend fun`, called directly from a coroutine. Exceptions propagate without a `throws` declaration; suspension alone does not switch threads. `ensureActive()` matches the post-fetch Swift cancellation check. |
| `prefix`, `compactMap`, `sorted`, `.first` | `take(7)`, `mapNotNull`, `sortedWith(compareByDescending(...).thenBy(...))`, `firstOrNull()`. Sorting remains stable for equal scores and dates. |

`when` expresses the scoring branches, and `coerceIn(0, 100)` clamps only the
final score. Private helper functions keep each activity's rules readable.
There is no additional use-case interface, DI framework or new dependency.
Domain imports only its own types and the existing coroutine primitives.
`timeZoneId` follows Kotlin naming while preserving the iOS `timeZoneID` value.

English explanations deliberately match the iOS domain strings verbatim.
No localization resource dependency was introduced into domain. Policies are
passed through unchanged; Phase 2 does not implement cache or network behavior.
Phase 3 subsequently added the city model, repository contract and search use case.

## Phase 3: networking and repositories

`OpenMeteoServices` shares one injectable OkHttp client across the geocoding and
forecast Retrofit services. Kotlin serialization decodes API DTOs, and the
repositories map them into domain values. The existing weather contract and
scoring code are unchanged. `AppContainer` connects the dependencies using
constructors. Phase 4 connects the search use case to the UI; requests only start
after an explicit valid Search action.

City search preserves trimming, the two-character minimum and result order.
The forecast request sends all seven iOS daily fields, `forecast_days=7` and the
city's time zone, falling back to `auto` only for null. Mapping preserves nullable
measurements and rejects mismatched arrays with a meaningful exception.
Network, decoding and cancellation failures propagate to callers.

**Phase 7 policy update:** both `REGULAR` and `REFRESH` still fetch remote data on
every call. Successful nonempty forecasts are saved. Only `REGULAR` can fall back
to a valid cache; inconsistent array lengths and cancellation always propagate.

See [Phase 3 networking notes](docs/PHASE_3_NETWORKING.md) for the complete file
inventory, API/error contract, Swift equivalents, dependency rationale and tests.

## Toolchain decisions

Pinned versions are in `gradle/libs.versions.toml`: AGP 9.2.1, Gradle 9.4.1,
Kotlin/Compose compiler 2.2.10, Compose BOM 2025.11.00, Activity 1.11.0,
Lifecycle 2.9.4, Navigation Compose 2.9.5, Coroutines 1.10.2 and JUnit 4.13.2.
These are deliberate pins,
not claims about the newest releases. The Compose BOM aligns UI library
versions; its compiler is versioned with Kotlin instead.

AGP 9 supplies built-in Kotlin, so there is no separate
`org.jetbrains.kotlin.android` plugin. See the official
[AGP 9.2 compatibility table](https://developer.android.com/build/releases/agp-9-2-0-release-notes),
[built-in Kotlin guide](https://developer.android.com/build/migrate-to-built-in-kotlin)
and [Compose compiler setup](https://developer.android.com/develop/ui/compose/compiler).

Minimum SDK is 26 (Android 8), which keeps the learning baseline simple and
provides `java.time` for later date formatting. Compilation uses SDK 36.1 and
targets API 36, matching an installed SDK on this machine. JVM bytecode targets
Java 17. The build runtime requires JDK 17 or a compatible newer version;
the installed Android Studio runtime is JDK 25, supported by Gradle 9.4.1.
See [Gradle Java compatibility](https://docs.gradle.org/current/userguide/compatibility.html).

Phase 3 adds Retrofit 3.0.0 and its Kotlin serialization converter, OkHttp 4.12.0,
kotlinx.serialization JSON 1.9.0, and the matching Kotlin 2.2.10 serialization
compiler plugin. MockWebServer 4.12.0 is test-only. Phase 7 adds Room runtime/compiler
2.8.5 and KSP 2.3.14, reusing Kotlin serialization for cache payloads. No existing
version pins were changed. Schema version 1 is exported under `app/schemas/`.
Coroutine, lifecycle, JUnit and Compose UI test dependencies are configured;
Phase 2 needed no dependency changes. Phases 4 and 5 add Compose UI tests.

## Build and run

Open **this existing directory** in Android Studio, sync Gradle, and run `app`
on API 26 or newer. Select Studio's bundled JDK for Gradle. The app opens directly
to City Search. Light/dark previews are in
`presentation/citysearch/CitySearchPreviews.kt` and
`presentation/recommendations/ActivityRecommendationsPreviews.kt`.

Required SDK packages: `platforms;android-36.1`, `build-tools;36.0.0` and
`platform-tools`. Point `local.properties` to your SDK (`sdk.dir=...`) or set
`ANDROID_HOME`. `local.properties` is machine-specific and ignored by Git.

From the Android project directory, this macOS example uses Android Studio's
bundled runtime and keeps build caches inside this project:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export GRADLE_USER_HOME="$PWD/.gradle-user-home"
export ANDROID_USER_HOME="$PWD/.android-user-home"
./gradlew --no-daemon -Pkotlin.compiler.execution.strategy=in-process \
  :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
```

On other systems set `JAVA_HOME` to your JDK; Windows uses `gradlew.bat`.
The first build needs access to the official Gradle, Google Maven and Maven
Central repositories. The wrapper pins and verifies the distribution checksum.
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

`testDebugUnitTest` runs 204 tests on the JVM: 48 Phase 2 tests,
69 Phase 3 tests, 25 Phase 4 tests, 31 Phase 5 tests, 4 Phase 6 tests and
27 Phase 7 cache/repository tests. HTTP tests use local
MockWebServer instances, with no
emulator or live Open-Meteo access. Its HTML report is at
`app/build/reports/tests/testDebugUnitTest/index.html`, and JUnit XML is in
`app/build/test-results/testDebugUnitTest/`. Compile Compose tests with
`:app:assembleDebugAndroidTest` and run them using `:app:connectedDebugAndroidTest`
with an emulator/device. This runs 54 tests: all 39 Compose tests plus 15 Room
persistence tests. They use fake/local data and make no live API calls. Room tests
use isolated in-memory databases, plus one isolated file close/reopen check.

## Phase boundaries

| Phase | Scope | Status |
| --- | --- | --- |
| 1 | Project setup, architecture, Material 3 shell, dependencies and learning notes | Implemented; verification recorded below |
| 2 | Weather domain models, repository interface, scoring and focused iOS parity tests | Complete: 48 tests passed |
| 3 | Open-Meteo networking, DTO mapping and repositories | Complete: 69 new tests passed; 117 total |
| 4 | City search, selection and state handling | Complete: 25 new JVM tests and 16 Compose tests passed; live search verified |
| 5 | Recommendations, best days, ordering, refresh and navigation | Complete: 31 new JVM tests and 17 new Compose tests passed; full live flow verified |
| 6 | Integration testing and quality review | Complete: 4 new JVM tests and 6 new Compose tests; three presentation defects fixed |
| 7 | Room persistence and offline fallback | Complete: 27 new JVM and 15 Room tests; all 204 JVM and 54 device tests passed |

Each subsequent phase should explain Swift/Kotlin equivalents, architecture
choices and new language features, then report its checks and remaining issues.
Application implementation is complete through Phase 7. The final GitHub review
and publication do not add application features. Phase reports below retain the
status and scope recorded when each phase finished.

## Phase 7: Room persistence

See [Phase 7 persistence and verification](docs/PHASE_7_PERSISTENCE.md) for the
cache contract, file inventory, Swift/Room differences, test results and live
online/offline acceptance. `WeatherRepository` and `RemoteWeatherRepository`
retain their existing names. UI and scoring source files are unchanged.
All 204 JVM, 15 Room and 39 Compose tests pass with no failures or skips. Debug
build and lint pass; lint has zero errors and 17 existing version advisories.

City search still needs the network. A new offline forecast load needs the exact
coordinates and time zone of a previously cached city, a nonempty entry and an
age between zero and six hours inclusive. Search state itself is not persisted.
Expired/corrupt cache entries are ignored; cache failures preserve the original
network error. There are no migrations or destructive database recovery.

## Phase 6: Quality review and verification (historical)

The review preserves all 173 previous JVM and 33 previous Compose tests, scoring
and API behavior. Search now scrolls its form and content together so short
screens and large fonts cannot collapse the results viewport. Long city titles
ellipsize to one line in the recommendations toolbar, retaining their complete
accessibility text. Known transport failures now use localized retry messages
instead of resolver/socket diagnostics. Architecture, request handling,
dependencies and networking remain unchanged.

All **177 JVM tests and 39 Compose tests passed**, with zero failures/errors/skips.
Debug and Compose test APK builds passed; lint passed with zero errors and the
same 17 version advisories. Verification ran on Medium_Phone_API_36.1 (API 36)
on 15 November 2026.

Live acceptance covered offline failure/recovery, refresh, Back, rotation,
light/dark themes, large text and compact/tablet display sizes. Automated
accessibility semantics checks passed; complete manual TalkBack speech/traversal
verification remains outstanding because of emulator service issues. Recorded
emulator settings were restored after testing.

See [Phase 6 quality review](docs/PHASE_6_QUALITY.md) for the review matrix,
regression tests, emulator acceptance evidence, learning notes and limitations.
Room/offline caching remains Phase 7 work. No commits or pushes were made.

## Phase 5: Recommendations and verification (historical)

Selecting a city opens a typed Navigation Compose destination preserving its
coordinates, time zone and display details. The recommendation ViewModel receives
the real use case from AppContainer and exposes immutable StateFlow. The screen
renders loading, results, empty and error states; results display all four domain
recommendations in their original order. Date formatting remains presentation-only.

Pull-to-refresh uses REFRESH, keeps rows visible and preserves them with an alert
when refresh fails. An accessible Refresh button triggers the same action.
Cancellation never becomes a user-facing failure, and request checks prevent
stale completions. Toolbar and system Back clear the recommendations ViewModel
while retaining the search entry's query/results. Scoring and existing search
sources were not changed. Navigation Compose is the only new direct dependency.

| Check | Result |
| --- | --- |
| JVM tests | **173 executed and passed:** all 142 previous tests plus 31 new tests |
| Compose UI tests | **33 executed and passed:** all 16 previous tests plus 17 new tests, on Medium_Phone_API_36.1 (API 36) |
| Test failures, errors and skips | Zero in both suites, from generated JUnit XML |
| Debug build and UI test APK | Passed |
| Android lint | Passed: **zero errors, 17 version-update warnings** (16 existing and one Navigation advisory) |
| Live emulator flow | London search → UK London selection → recommendations → pull-to-refresh → Back; search query and results preserved |

The combined verification run completed in 1 minute 35 seconds on 15 November
2026. Live screenshots and UI hierarchies are in `app/build/phase5-smoke/`.
See [Phase 5 recommendations notes](docs/PHASE_5_RECOMMENDATIONS.md) for the file
inventory, Swift/Kotlin explanations, lifecycle details and verification evidence.
Loaded results are not persisted across process death. Room and offline fallback
remain deferred. No commits or pushes were made; work stops after Phase 5.

## Phase 4: City Search and verification (historical)

The route collects immutable StateFlow from an AndroidX ViewModel; the screen
renders five states and forwards callbacks. Button and keyboard submission share
the existing domain validation. Typing never triggers a request. A new Search
cancels its predecessor, and cancellation checks plus request versions prevent
late success/error completions from overwriting current state. ViewModel clearing
cancels outstanding work; configuration changes retain the query/results.

Rows retain the complete City and expose onCitySelected for Phase 5. Selection
currently shows a Snackbar acknowledgement; no recommendations screen exists.
Material semantics, stable test tags, resource strings and eight light/dark
previews support accessibility, testing and learning. No dependencies were added.
See [Phase 4 City Search notes](docs/PHASE_4_CITY_SEARCH.md) for the complete file
inventory, Swift/Compose equivalents, cancellation design and verification.

The combined debug build, JVM tests, lint, Compose test APK and emulator test run
completed successfully in 1 minute 16 seconds on 15 November 2026. The first
offline device-test attempt needed uncached Gradle test-runner components; an
online retry downloaded them and executed the tests successfully.

| Check | Result |
| --- | --- |
| Existing tests | All 48 Phase 2 and 69 Phase 3 tests passed; test files unchanged |
| New ViewModel tests | 25 passed |
| Total JVM tests | **142 executed, 142 passed, zero failures/errors/skips** |
| Compose UI tests | **16 compiled, executed and passed** on Medium_Phone_API_36.1 (API 36); zero failures/errors/skips |
| Debug build | Passed; APK at `app/build/outputs/apk/debug/app-debug.apk` |
| Android lint | Passed: **zero errors, 16 existing version-update warnings** |
| Live smoke test | Actual app launched; London search showed loading and live results; IME Search also completed successfully |

Screenshots and UI hierarchy captures are under `app/build/phase4-smoke/`.
The temporarily changed emulator keyboard preference was restored. Query/results
survive Activity recreation through the ViewModel; process-death restoration is
not implemented. Recommendations navigation and Room remain deferred. No commits
or pushes were made. See the Phase 4 notes for integrity verification.

## Phase 3 verification (historical)

On 15 November 2026, `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug`
completed successfully in 17 seconds using the installed JDK/SDK and project-local
caches. Dependencies were downloaded during setup; tests use only local servers.

| Check | Result |
| --- | --- |
| Android debug build | Passed; APK at `app/build/outputs/apk/debug/app-debug.apk` |
| Existing Phase 2 tests | 48 executed, 48 passed; source unchanged |
| New Phase 3 tests | 69 executed, 69 passed |
| Total JUnit | **117 executed, 117 passed, 0 failures, 0 errors, 0 skipped**, from JUnit XML |
| Android lint | Passed; **0 errors, 16 version-update warnings**; no checks suppressed |

The copied iOS forecast JSON passes through real Retrofit decoding, repository
mapping and the unchanged scorer: outdoor 85, surfing 85, indoor 65, skiing 20,
all on 2026-11-15. The iOS folder was read only; no iOS build was run. No commits
or pushes were made. No Phase 3 test/build failures remain. Public API and device
smoke testing, feature screens and offline support remain outside this phase.

## Phase 2 verification (historical)

The combined `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` invocation
completed successfully in 21 seconds, using `--offline`, the installed JDK/SDK
and project-local caches. No SDK, dependency or app feature was added.

| Check | Result |
| --- | --- |
| Android debug build | Passed; APK generated at `app/build/outputs/apk/debug/app-debug.apk` |
| JUnit | **48 executed, 48 passed, 0 failures, 0 errors, 0 skipped**, read from JUnit XML |
| Android lint | Passed; **0 errors, 12 existing advisory warnings** about newer versions |
| iOS integrity | All **54** non-Git files matched the pre-task SHA-256 snapshot; Git remained clean |

Tests port the iOS snowy, rainy, clear, default, empty, missing-data and equal-day
fixtures, and transcribe the decoded values from `ForecastSuccess.json`.
They check complete recommendations against independently calculated values.
Additional checks cover every scoring threshold, all storm codes 95–99 and
their neighbors, score clamping, required and optional nulls, zero-score dates,
explanation priority, stable duplicate-date ties, activity ordering, seventh-day
inclusion, eighth-day exclusion, argument forwarding and failure/cancellation
propagation. Boundary rows inside a test are not counted as separate JUnit tests.

See `docs/SCORING_PARITY.md` for the exact contract and fixture results. Swift
tests were not run; parity evidence comes from source inspection and Android
tests against the ported fixtures and independently calculated expectations.
No unresolved Phase 2 failures remain. The UI remains the Phase 1 shell, and
networking, Compose feature screens and Room are deferred. No commits or pushes
were made; work stopped after Phase 2.

## Phase 1 verification (historical)

Verified on 15 November 2026 using Android Studio's bundled JDK 25, SDK 36.1
and project-local Gradle/Android caches:

- `:app:assembleDebug`: **passed**, producing the debug APK (11,624,982 bytes).
- `:app:lintDebug`: **passed**, zero errors and 12 advisory warnings about newer
  SDK/target/toolchain/library versions. The documented compatible versions are
  pinned intentionally; no lint checks or errors were suppressed.
- `:app:testDebugUnitTest`: **NO-SOURCE**, as expected. No unit tests ran.
- The final combined invocation succeeded in 12 seconds using `--offline`.
- The Gradle wrapper JAR and distribution were checked against official SHA-256
  checksums. All source resource/manifest XML files also parsed successfully.
- All 54 non-Git iOS files matched their pre-implementation SHA-256 snapshot,
  and a read-only Git status check remained clean. No iOS builds were run.

The initial lint run caught two API 27 navigation-bar theme attributes on the
API 26 baseline. They were removed; `enableEdgeToEdge()` handles system bars.
The initial build also reported that a dependency's `libandroidx.graphics.path.so`
could not be stripped and was packaged unchanged. This did not prevent APK
generation.

The shell was not launched on an emulator/device, and previews were not visually
verified. At the end of Phase 1, domain implementation and parity tests were
still deferred. No commits or pushes were made.

The subsequent package-structure adjustment added documentation-only domain/data
subdirectories and `core`, and assigned DTO ownership to `data.dto`. Source and
build configuration hashes were checked for equality; this documentation-only
adjustment did not require another build or test run.
