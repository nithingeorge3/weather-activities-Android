# Phase 6: Integration testing and quality review

## Scope and changes

The review covers validation and error states, scoring presentation, navigation,
cancellation, refresh, offline failures, accessibility, themes, font/display sizes,
test reliability, architecture and documentation. The existing 173 JVM and 33
Compose test methods are preserved. No scoring, API, repository or domain behavior
is changed. ViewModel request/cancellation behavior is unchanged; known transport
diagnostics now select localized error text. No dependency or package is added.

Three presentation defects were confirmed and fixed:

1. City Search kept its form outside a weighted results viewport. At 200% text on
   a 640 × 360 dp landscape screen, the viewport exposed only a small slice of a
   city name and could not display its details. The form and content now share one
   LazyColumn, so controls, results and messages can all scroll into view. There
   is no nested vertical scroller, and content is clipped to the viewport inside
   system insets. The search ViewModel's request flow, explicit submission,
   stable city keys and navigation ownership remain unchanged.
2. A long city title wrapped across three lines in the fixed-height recommendations
   toolbar at large text size. It now ellipsizes to one line. The semantics still
   expose the full city name as a heading; Back and Refresh retain their touch
   targets. Activity names, explanations and best-day text are not truncated.
3. Actual offline DNS failures displayed hostnames and resolver diagnostics.
   A small shared presentation helper maps unknown-host, socket/connection and
   timeout exceptions to the existing localized retry messages. Useful domain
   errors and other supplied messages remain intact. Repository exceptions and
   cancellation propagation are unchanged; refresh retains its existing alert.

The first defect was reproduced on the emulator and by a new short-screen test.
The title regression test failed with three lines before the fix and passes with
one afterward. Pre-fix screenshots are in app/build/phase6-review/.

## Review findings

| Area | Review evidence |
| --- | --- |
| Search validation | Existing tests cover Unicode trimming, two-character validation, disabled button and IME guards, explicit submission, query retention, empty results and errors. UI and execution share the same domain validation. |
| Scoring presentation | The unchanged 48 scoring tests retain fixture, boundary, missing-data, tie and seven-day checks. Presentation forwards domain ranking/scores/explanations and formats date-only values without time-zone conversion. All four rows are covered by existing UI tests. |
| Navigation | Typed city arguments preserve coordinates and nullable time zone. Destination-owned ViewModels retain search beneath recommendations. Existing tests cover toolbar/system Back, another city and saved-back-stack restoration. |
| Cancellation | ViewModel scope cancels destination work. Request versions and ensureActive prevent late success/failure from replacing newer state. CancellationException is rethrown, never displayed as failure. Existing tests exercise cooperative and late-completing dependencies. |
| Refresh | REFRESH is forwarded; concurrent refresh attempts are ignored. Existing rows remain visible during refresh and on failure. Dismiss/retry and empty-success behavior are covered. |
| Offline errors | New tests combine real Retrofit decoding, repositories, use cases and ViewModels against a local HTTP server. Disconnected initial requests produce errors, retry recovers, and an HTTP 503 refresh retains exact prior results before recovery. |
| Accessibility | Controls use Material semantics; city rows merge name/region/country into a labelled button. Recommendations merge title, score, explanation and day. Heading/live-region semantics are present. New tests check merged content, full long-title semantics and minimum 48 dp button targets. |
| Themes | Existing tests cover light/dark states; a new large-text dark recommendation-card check verifies all content remains represented. |
| Layout | New tests use a 360 × 320 dp viewport at 200% font scale for search, plus a narrow large-text recommendations screen. These target the confirmed clipping defects. |
| Reliability | Original test sources are unchanged. Automated tests use fakes or loopback HTTP, never live Open-Meteo. New HTTP waits have bounded real-time deadlines outside the virtual coroutine scheduler. |
| Architecture | Single module and manual AppContainer remain appropriate. Screens render immutable state/callbacks; routes own collection and navigation; ViewModels call use cases. Domain is Android-independent; networking and persistence concerns stay out of UI. |
| Documentation | Current README status, counts and scope are updated after final verification; older phase reports remain explicitly historical. |

## Added regression tests

- NetworkFlowIntegrationTest: two JVM tests for disconnected search/retry and
  initial forecast failure/retry/refresh failure/recovery through the real stack.
- CitySearchQualityTest: four Compose tests for short-screen city selection,
  reachable Search, readable error/return to input, and accessible city buttons.
- RecommendationsQualityTest: two Compose tests for long city toolbar titles and
  merged dark-theme card content at large text size.
- NetworkFailurePresentationTest: two JVM tests covering DNS, connection and
  timeout errors through both ViewModels, selecting localized fallbacks while
  keeping query/city state and avoiding inappropriate refresh alerts.

The new network tests disable transparent connection retry so deliberate socket
failures are observable. They bind to 127.0.0.1 explicitly: using localhost after
an intentional disconnect initially selected an unbound IPv6 fallback route on
this host. Fixing the fixture avoids changing production retry behavior.

The first pre-fix scroll-helper run was stopped after reproducing the failure:
its zero-height child viewport could not complete scroll-to-node. The regression
uses bounded touch gestures instead. Lazy content is located after scrolling,
not assumed to be composed while off-screen. Tests use no arbitrary sleeps or
live network dependencies.

## Swift/Kotlin learning notes

A SwiftUI ScrollView/LazyVStack and a Compose LazyColumn both let content exceed
the visible height. In Compose, a fixed sibling Column can consume all constraints
before a weighted list is measured; putting the form and rows in the same list
keeps them reachable. Lazy items are composed as needed, so UI tests must scroll
before looking up an off-screen item.

SwiftUI lineLimit/truncationMode correspond to Text maxLines/overflow. Ellipsis
changes visible layout, while the full Text value remains in accessibility
semantics. Compose's merged semantics are comparable to grouping related SwiftUI
accessibility elements; combining an activity card prevents fragmented reading.

Coroutine test dispatchers control virtual work, but OkHttp uses real threads.
Bounded StateFlow waits on an IO dispatcher use wall-clock time and synchronize
on an observed state, rather than assuming a delay means a request finished.

Android references used in the review:
[semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics),
[scalable content](https://developer.android.com/develop/ui/compose/accessibility/scalable-content),
and [accessibility inspection](https://developer.android.com/develop/ui/compose/accessibility/inspect-debug).

## Automated verification

All 177 JVM tests (173 original + 4 new) and 39 Compose tests (33 original + 6 new)
pass, with zero failures, errors or skips in generated JUnit XML. The original
suite files and assertions remain unchanged. Debug and Compose test APK builds
pass. Lint reports zero errors and the same 17 SDK/toolchain/dependency version
advisories; no checks were suppressed and no versions were upgraded. The final
combined run completed in 1 minute 48 seconds on 15 November 2026.

Command, from the existing Android directory:

```sh
JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' \
GRADLE_USER_HOME="$PWD/.gradle-user-home" ANDROID_USER_HOME="$PWD/.android-user-home" \
./gradlew --no-daemon --console=plain \
  -Pkotlin.compiler.execution.strategy=in-process -Pandroid.builder.sdkDownload=false \
  :app:assembleDebug :app:testDebugUnitTest :app:lintDebug \
  :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest
```

Reports are in app/build/reports/tests/testDebugUnitTest/index.html,
app/build/reports/androidTests/connected/debug/index.html and
app/build/reports/lint-results-debug.html. Counts come from XML, not source-code
method counts; table-driven cases within a method are not separate executed tests.

## Emulator acceptance

Acceptance uses the actual debug APK and live Open-Meteo separately from the
repeatable automated suite. Screenshots, UI hierarchies and the initial device
settings are in app/build/phase6-review/. The emulator is Medium_Phone_API_36.1,
Android API 36.

Verified: empty/one-character search stays idle, a deliberately nonexistent
city returns the empty state, and London search/selection displays all four ranked
recommendations. With Wi-Fi and mobile data disabled, refresh shows the existing
alert and keeps all four cards after dismissal. Back preserves London and its
results. Selecting a city while offline shows an initial forecast error; searching
offline shows a search error rather than empty results. Re-enabling networking
allows search and forecast retry to recover, and pull-to-refresh succeeds.

The final APK shows localized retry messages for offline search and forecast
loads, with no resolver/hostname diagnostics. Both retry paths recover online.
The display matrix includes the default 411 × 914 dp phone at 100% and 200% text,
a 360 × 640 dp phone at 200% in portrait and landscape, and an 800 × 1280 dp tablet
override at 130% text. Light and dark screenshots were visually inspected.
The short-screen city rows can now be scrolled into full view and selected;
content stays inside the system insets. Recommendations remain available after
rotating while networking is disabled, and Back keeps the original search state.

TalkBack 16.0.0.777931756 was enabled temporarily; service binding and touch
exploration were confirmed. Its optional notification request was declined.
The emulator logged TTS initialization/failover and input-binding errors. A
visible accessibility focus was observed on the system permission dialog and
keyboard focus reached the app's Back button, but reliable TalkBack traversal
through the app and spoken output could not be established. These are **not
claimed as passing manual checks**. Automated Compose checks did pass for merged
city/card content, heading semantics, full city labels and touch targets. A
physical-device TalkBack speech/traversal check remains outstanding.

Hierarchy dumps appeared to disturb accessibility-service startup; the final
TalkBack attempt used direct screenshots and service diagnostics. The
[official TalkBack navigation guide](https://support.google.com/accessibility/android/answer/6006598)
informed the gesture/keyboard checks. Logs and screenshots are retained with the
acceptance artifacts rather than treating service startup as proof of app access.

All recorded display, font, rotation, night-mode, Wi-Fi/mobile-data, airplane-mode
and accessibility-service settings were restored and compared with the initial
snapshot. The equality check passed. TalkBack is disabled again; no additional
app or voice package was installed.

## Files and scope

Production changes: CitySearchScreen.kt, ActivityRecommendationsScreen.kt,
CitySearchViewModel.kt, ActivityRecommendationsViewModel.kt, and the new shared
presentation/ErrorMessages.kt. The latter contains only display-message mapping,
not networking or business rules. Tests added: NetworkFlowIntegrationTest.kt,
NetworkFailurePresentationTest.kt, CitySearchQualityTest.kt and
RecommendationsQualityTest.kt. README files and this review report document the
current behavior. No architecture reorganization or dependency additions.

## Limitations

The final SHA-256 audit matched all 53 inspected iOS files to the pre-task
snapshot, with no additions/removals; read-only Git status was clean. All existing
Android test sources, scoring/domain, API/networking, data/repository and DI
sources matched their original hashes. Changes are limited to presentation,
the new regression tests and documentation. No original files were removed.

Room/offline persistence remains deferred. Previously loaded recommendations are
retained only in memory; a fresh offline load reports an error. Loaded search and
forecast data are not restored after process death. The checks use one API 36
emulator with display overrides, not physical phones/tablets or an API 26 device.
English is the only supplied translation; domain explanations retain their iOS
wording. This review does not claim an accessibility certification or comprehensive
assistive-technology/device coverage. Work stops after Phase 6. No commits or
pushes were made.
