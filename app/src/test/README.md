# JVM unit tests

204 tests pass: all 48 unchanged Phase 2 recommendation tests, 69 Phase 3
tests (CityService 15, ForecastService 16, CityRepository 8, WeatherRepository 16,
SearchCitiesUseCase 11, AppContainer 3), 25 CitySearchViewModel tests,
24 ActivityRecommendationsViewModel tests and 7 recommendation presentation/
navigation-value tests, 2 NetworkFlowIntegrationTest cases and
2 NetworkFailurePresentationTest cases, plus 27 Phase 7 tests. All 177
pre-Phase-7 test methods and their source files remain unchanged.
Counts come from generated JUnit XML;
rows inside table-driven test methods are not counted separately.

Domain/repository tests use fakes. HTTP tests use MockWebServer on loopback with
the production Retrofit converter and request construction. Three AppContainer
integration tests cover wiring, decoding/mapping/scoring and malformed arrays.
No tests call live Open-Meteo endpoints or access the iOS directory at runtime.
The resources/fixtures README records the copied iOS JSON fixture provenance.

Run `./gradlew :app:testDebugUnitTest` from the Android project directory.
Reports: `app/build/reports/tests/testDebugUnitTest/index.html` and JUnit XML in
`app/build/test-results/testDebugUnitTest/`.
See `docs/SCORING_PARITY.md` and `docs/PHASE_3_NETWORKING.md` at the project root.
The Phase 4 ViewModel tests use a controlled Main dispatcher and fake repositories,
including cancelled requests that return or fail late. Compose tests live in
src/androidTest. Phase 5 adds controlled cancellation, refresh success/failure,
retained rows, policy/coordinate/time-zone forwarding, date formatting and typed
navigation argument round-trip tests. See docs/PHASE_4_CITY_SEARCH.md and
docs/PHASE_5_RECOMMENDATIONS.md for verification.

Phase 6 connects real Retrofit, repositories and use cases to ViewModels against
MockWebServer. It covers initial disconnection, retry, refresh failure retaining
results and recovery, with bounded StateFlow waits and explicit IPv4 loopback.
Two additional ViewModel tests verify that DNS, connection and timeout diagnostics
select localized screen messages while keeping retry state intact.
See docs/PHASE_6_QUALITY.md for verification and test reliability findings.

Phase 7 adds 21 WeatherRepositoryCacheTest cases for network-first saving/update,
zero/six-hour/future/expired boundaries, REGULAR fallback, REFRESH failure, empty
success, inconsistent arrays, decoding errors, cache failures and cancellation.
Four ForecastCacheKeyTest cases verify Swift unsigned bit patterns, signed zero,
coordinate precision and time-zone identity. Two CacheInitializationTest cases
verify lazy initialization, continued search/scoring when storage fails, and
preservation of the original network error. Clocks are fixed; no sleeps or
live network are used. Real Room tests live under src/androidTest/persistence.
See docs/PHASE_7_PERSISTENCE.md for results and the original test preservation audit.
