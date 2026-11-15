# Device tests — Phases 4–7

CitySearchScreenTest contains 16 deterministic tests using fake state or a fake
repository. They cover initial/disabled/enabled controls, guarded button and
keyboard submission, loading/results/empty/error rendering, row selection,
nullable city details, duplicate IDs, dark appearance and route/ViewModel wiring.
Test tags locate controls and rows; no live Open-Meteo calls are made.

Phase 5 adds 13 ActivityRecommendationsScreenTest cases for states, all four
cards, best-day fallback, Back/retry, refresh button and gesture, retained rows,
refresh failure alert and dark appearance. Four RecommendationsNavigationTest
cases exercise the real AppContainer/use cases with fake services: complete
search/selection/refresh/Back, refresh failure and recovery, cancellation on Back,
and saved-back-stack restoration with retained ViewModels.

Phase 6 adds four CitySearchQualityTest cases for short viewports at 200% text
and accessible city buttons, plus two RecommendationsQualityTest cases for long
toolbar titles and merged dark-theme card semantics. All original 33 tests remain
unchanged.

Compile with ./gradlew :app:assembleDebugAndroidTest and execute with
./gradlew :app:connectedDebugAndroidTest on an emulator/device. Phase 6 executed
all 39 tests successfully on Medium_Phone_API_36.1 (API 36), with zero failures,
errors or skips. Reports are in
app/build/reports/androidTests/connected/debug/ and XML results in
app/build/outputs/androidTest-results/connected/debug/.

The separate manual smoke test used live Open-Meteo through the actual app;
its screenshots are in app/build/phase4-smoke/ and app/build/phase5-smoke/.
The Phase 5 live flow covers London search, selection, recommendations,
pull-to-refresh and Back with the original query/results retained.
Phase 6 acceptance captures are in app/build/phase6-review/.
JVM tests in src/test run without an emulator. See docs/PHASE_6_QUALITY.md.

Phase 7 adds 15 ForecastCacheStoreTest instrumentation tests: real Room save/load,
update uniqueness, separate keys, nulls/order, empty and corrupt payloads, failed
encoding, repository fallback, refresh failure, time boundaries, open failures,
cancellation on Room shutdown, concurrent upserts and disk close/reopen. Each
case gets an isolated in-memory database; the disk test uses a unique filename
and deletes only its own database. All 39 existing Compose tests are unchanged.
The current device run executed 54 tests (39 Compose + 15 persistence), all passed
with zero failures/errors/skips. See docs/PHASE_7_PERSISTENCE.md for verification.
