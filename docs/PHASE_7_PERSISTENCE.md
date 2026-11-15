# Phase 7: Room persistence and offline forecasts

Completed on 15 November 2026. This phase adds forecast persistence to the existing
Android application. No scoring, API, navigation, screen or ViewModel source is
changed. All 177 previous JVM tests and 39 previous Compose tests remain intact.

## Architecture

The existing domain `WeatherRepository` interface and concrete
`RemoteWeatherRepository` keep their names. The repository accepts a nullable
`ForecastCache`, with the production `ForecastCacheStore` supplied through
`AppContainer`. Omitting the cache remains useful for the existing network-only
tests; the actual Application always supplies the Room store.

```mermaid
flowchart LR
    A[Application / AppContainer] --> R[RemoteWeatherRepository]
    R --> N[Existing ForecastService]
    R --> C[ForecastCache contract]
    C --> S[ForecastCacheStore]
    S --> D[CachedForecastDao]
    D --> DB[ForecastDatabase / SQLite]
```

All persistence components live in the existing `persistence` package:

- `ForecastCache.kt`: suspend load/save contract, immutable `CachedForecast`,
  and `ForecastCacheKey`.
- `CachedForecastEntity.kt`: one row per key, containing JSON and a fetch timestamp
  stored as epoch milliseconds.
- `CachedForecastDao.kt`: suspending lookup and atomic `@Upsert` for replacement.
- `ForecastDatabase.kt`: schema version 1, persistent `forecast-cache.db`.
- `ForecastCacheStore.kt`: domain/storage mapping and JSON encoding/decoding,
  using the existing Kotlin serialization library.

The cache key matches the iOS unsigned IEEE-754 bit patterns for latitude and
longitude, followed by the supplied time-zone string. Null means `auto`; no
coordinate rounding or time-zone normalization is added. Signed zero and nearby
coordinates remain distinct. The storage-only serializable model is private;
domain types remain free of Room, Android and serialization dependencies.

The Application owns one store. A synchronized Kotlin `lazy` property obtains its
DAO only during the first cache operation on `Dispatchers.IO`. Room construction,
opening and serialization therefore occur outside startup and the UI thread.
If storage fails, the repository still returns valid network data. Failed reads
preserve the original network exception. Cancellation is always rethrown, including
Room's cancellation when its query scope is closed.

Room runtime/compiler 2.8.5 and KSP 2.3.14 are the only new direct dependencies or
plugins. No existing version pin changed. Coroutine support is supplied by Room
runtime; a separate Room KTX/testing library is unnecessary here. Schema export
is enabled under `app/schemas/`. There are no migrations, destructive fallback,
background workers, cache eviction or additional architecture layers.

References: [Room releases](https://developer.android.com/jetpack/androidx/releases/room),
[KSP releases](https://github.com/google/ksp/releases), and
[Room database testing](https://developer.android.com/training/data-storage/room/testing-db).

## Network and cache behavior

The reference is the read-only iOS `WeatherRepository.swift`,
`ForecastCacheStore.swift`, `CachedForecastEntity.swift`, their tests and
`WeatherPersistence.swift`.

| Situation | Android behavior, matching the forecast-cache contract |
| --- | --- |
| REGULAR or REFRESH load | Request network data first, even if cache is fresh. |
| Nonempty successful forecast | Map/validate all fields, then save the full list and fetch time. |
| Empty successful forecast | Return empty, without overwriting or reading the cache. |
| Save/open/encoding error | Keep the valid network result; cancellation still propagates. |
| REGULAR network/HTTP/decoding failure | Try the exact-key cache. |
| Valid cache | Nonempty days and age from zero through six hours inclusive. |
| Cache older than six hours or dated in the future | Propagate the original network failure. |
| Missing, empty, corrupt or unreadable cache | Propagate the original network failure. |
| REFRESH failure | Do not read cache; propagate failure so the existing UI retains rows and shows its alert. |
| Inconsistent API parallel-array lengths | Propagate the existing validation exception; never mask it with cached data. |
| Cancellation | Never turn it into fallback, success or an ordinary error. Check coroutine activity after dependencies return. |

The repository owns freshness policy and an injectable clock/maximum age. The
store owns persistence only. Nullable values and input order are preserved, and
the repository/cache never impose a seven-day limit; the unchanged use case does.
Expired/corrupt rows remain unused until a later successful save replaces them.

## Swift and Kotlin learning notes

| Swift reference | Kotlin/Android implementation |
| --- | --- |
| `ForecastCacheProtocol`, `async throws` | `ForecastCache` interface with suspend functions; exceptions propagate naturally. |
| `CachedForecast` struct | Immutable Kotlin data class with generated equality. |
| SwiftData `@Model`, unique attribute | Room `@Entity`, primary key and generated DAO implementation. |
| Fetch then update/insert and save | A lookup query and atomic `@Upsert`; payload and timestamp update together. |
| `@ModelActor` isolation | Room's suspend queries/transactions plus IO dispatching; Kotlin `lazy` serializes provider initialization. This is not general actor isolation. |
| `JSONEncoder` / `JSONDecoder` | Existing kotlinx.serialization with a private storage model, keeping domain independent. |
| `Date` / `TimeInterval` | `Instant` / `Duration`; SQLite persists the timestamp at millisecond precision. |
| `Double.bitPattern` | `toRawBits()` formatted as an unsigned decimal Long. |
| Optional startup cache | Deferred database access whose ordinary failures are isolated by the repository. |
| `Task.checkCancellation()` | `ensureActive()` and explicit `CancellationException` propagation. |

The Swift persistence factory can attempt an in-memory fallback after persistent
container failure. Android instead treats unavailable Room operations as optional
and continues with network data; no extra fallback database is needed for the
requested behavior. In-memory Room databases are used for isolated tests.

## Automated tests and results

| Suite/check | Actual result |
| --- | --- |
| Existing JVM suite | 177 preserved and passed; original test source hashes unchanged. |
| New JVM tests | 27 passed: repository/cache 21, cache keys 4, initialization/DI 2. |
| Total JVM | **204 executed, 204 passed, 0 failures/errors/skips.** |
| Existing Compose suite | **39 executed and passed**, original source files unchanged. |
| Room instrumentation | **15 executed and passed** with actual generated Room code. |
| Total device suite | **54 executed, 54 passed, 0 failures/errors/skips.** |
| Debug APK and test APK | Built successfully. |
| Android lint | Passed: **0 errors, 17 existing version advisories**, no suppressed checks. |

Counts are taken from generated JUnit XML, not source method estimates. Table-driven
boundary rows are not counted separately. The full final Gradle invocation passed
in 1 minute 19 seconds; it reused the already-passing, unchanged JVM task outputs
and executed all 54 device tests with the final instrumentation test source.

The new JVM tests use fakes and a fixed clock. They cover network-first success,
save/update, exact six-hour boundaries, future/empty/missing cache, REFRESH,
mapping/decoding errors, storage failures, different coordinates/zones, full day
order/nulls and cooperative or swallowed cancellation. Initialization tests verify
that constructing AppContainer and searching never open Room, and that network
scoring works when the DAO provider fails.

The Room tests each get an isolated in-memory database. They verify the iOS fixture
round-trip, timestamp precision, update uniqueness, distinct cities/zones,
nullable fields/order, empty/corrupt data, failed encoding preserving the previous
row, new-repository fallback, refresh failure, time boundaries, database-open
failure, shutdown cancellation and concurrent upsert atomicity. One additional
case within the 15 tests opens/closes/reopens a uniquely named disk database and
deletes only that test database in cleanup.

No automated test calls live Open-Meteo. The initial instrumentation test compile
needed explicit `close()` cleanup because this RoomDatabase type is not Closeable.
One test initially treated database closure as an ordinary error; actual Room
cancels its query scope, so the corrected test asserts cancellation propagation.
The first emulator install attempt executed zero tests because a previously
installed APK had a different debug signature. The runner's cleanup removed that
installation; the subsequent install and final full suite passed. These setup/test
issues are resolved, and production cancellation behavior was not weakened.

Run from the Android directory:

```sh
JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' \
GRADLE_USER_HOME="$PWD/.gradle-user-home" ANDROID_USER_HOME="$PWD/.android-user-home" \
./gradlew --no-daemon --console=plain \
  -Pkotlin.compiler.execution.strategy=in-process -Pandroid.builder.sdkDownload=false \
  :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:connectedDebugAndroidTest
```

Reports: `app/build/reports/tests/testDebugUnitTest/index.html`,
`app/build/reports/androidTests/connected/debug/index.html`,
`app/build/reports/lint-results-debug.html` and their XML counterparts. The debug
APK is `app/build/outputs/apk/debug/app-debug.apk`.

## Live emulator acceptance

The actual debug APK was exercised on Medium_Phone_API_36.1 (Android API 36)
against live Open-Meteo, separately from deterministic tests.

1. Fresh startup and City Search worked before any database existed, confirming
   lazy initialization. London UK search/selection saved seven forecast days.
2. Back preserved the query and search results. With Wi-Fi and mobile data both
   disabled, selecting UK London created a new recommendations ViewModel and
   returned the same four recommendations from Room. All rendered scores,
   explanations and recommended days matched the online screen exactly.
3. Offline pull-to-refresh showed the existing failure alert. Dismissal retained
   all four cards, and the persisted payload/timestamp were unchanged.
4. Selecting uncached London, Canada offline showed the existing initial-load
   error. It did not reuse the UK entry.
5. Restoring connectivity and retrying loaded Canada and saved a second distinct
   coordinate/time-zone entry.
6. Returning to UK London and pulling to refresh online updated its timestamp
   without adding another row or changing Canada's entry.
7. The process was force-stopped and restarted. London was searched online to
   retrieve the city selection; no forecast had yet run, and the persisted rows
   were unchanged. Networking was then disabled before selection. UK London
   loaded offline with the same cards, demonstrating persistence across process
   restart rather than retention in a ViewModel or repository instance.
8. The original font scale and connectivity settings were restored, and the
   recorded settings snapshot matched exactly. Accessibility/airplane mode were
   unchanged.

Screenshots, UI XML, database snapshots, acceptance assertions and restored
settings are under `app/build/phase7-review/`. Key screenshots include
`online-recommendations.png`, `offline-cached-recommendations.png`,
`offline-refresh-error.png`, `offline-uncached-city.png`,
`online-refresh-success.png` and `offline-after-process-restart.png`.
Database snapshots verify row keys/counts, all seven days and timestamp changes;
no app database contents were edited to force an acceptance outcome.

## File inventory

Created:

- `app/src/main/java/com/example/weatheractivities/persistence/ForecastCache.kt`
- `app/src/main/java/com/example/weatheractivities/persistence/CachedForecastEntity.kt`
- `app/src/main/java/com/example/weatheractivities/persistence/CachedForecastDao.kt`
- `app/src/main/java/com/example/weatheractivities/persistence/ForecastDatabase.kt`
- `app/src/main/java/com/example/weatheractivities/persistence/ForecastCacheStore.kt`
- `app/schemas/com.example.weatheractivities.persistence.ForecastDatabase/1.json`
- `app/src/test/java/com/example/weatheractivities/data/repository/WeatherRepositoryCacheTest.kt`
- `app/src/test/java/com/example/weatheractivities/persistence/ForecastCacheKeyTest.kt`
- `app/src/test/java/com/example/weatheractivities/di/CacheInitializationTest.kt`
- `app/src/androidTest/java/com/example/weatheractivities/persistence/ForecastCacheStoreTest.kt`
- `docs/PHASE_7_PERSISTENCE.md`

Modified:

- `app/src/main/java/com/example/weatheractivities/data/repository/RemoteWeatherRepository.kt`
- `app/src/main/java/com/example/weatheractivities/di/AppContainer.kt`
- `app/src/main/java/com/example/weatheractivities/WeatherActivitiesApplication.kt`
- `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`
- `README.md`, `app/src/test/README.md`, `app/src/androidTest/README.md`
- The existing README files under `data`, `data/repository`, `di` and `persistence`.

## Integrity and limitations

All 53 inspected iOS files match the SHA-256 snapshot from before Phase 7, with no
created, modified or deleted files; read-only Git status is clean. No iOS build,
formatting or Git write operation ran. Existing Android test Kotlin sources,
domain/scoring, presentation and networking files are unchanged. No original file
was removed, no new project/package structure was introduced, and no commits or
pushes were made.

No Phase 7 build, lint-error, test or acceptance blocker remains. City search still
requires the network; only forecasts are persisted. Search results and selection
are not newly persisted across process death. Offline access therefore needs a
known selected city and a fresh matching entry; this is forecast caching rather
than an offline city catalog. The UI intentionally retains its existing appearance
and does not add a cache-age badge. Network-first loading can wait for the existing
30-second HTTP deadline before fallback. Expiry is tested deterministically in JVM
and actual Room tests, without waiting six hours on the emulator. Physical devices
and older API levels were not exercised in this phase. Work stops after Phase 7.
