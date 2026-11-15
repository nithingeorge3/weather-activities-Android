# Phase 5: Recommendations and navigation

City selection now opens recommendations through a two-destination Navigation
Compose graph. Both toolbar Back and system Back return to the existing search
entry with its typed query and results intact. No scoring, domain or repository
implementation changed. Room remains deferred.

## Reference behavior and architecture

The read-only iOS references were ActivityRecommendationsView.swift,
ActivityRecommendationsViewModel.swift, ActivityRecommendationRowViewData.swift,
WeatherActivitiesApp.swift, DependencyContainer.swift and the recommendations
ViewModel tests. The Android implementation preserves these responsibilities:

- Load with REGULAR; present idle/loading, results, empty or error.
- Render the domain order unchanged, including all four scores, explanations
  and best days. UI code neither rescored nor sorted the recommendations.
- Refresh only existing results, using REFRESH. Keep the existing rows visible
  while refreshing and when refresh fails.
- On refresh failure, show "Unable to Refresh" with the iOS message:
  "Showing previous recommendations. Please try again."
- Propagate cancellation without turning it into an error or refresh alert.

WeatherActivitiesApp owns a NavHost with search and recommendations destinations.
The route decodes the selected city, obtains a ViewModel scoped to that back-stack
entry, collects StateFlow with collectAsStateWithLifecycle and initiates the first
load through LaunchedEffect. loadIfNeeded prevents reloading on recomposition or
saved-back-stack restoration when a retained ViewModel already has a state.

AppContainer supplies the real GetActivityRecommendationsUseCase through the
ViewModel factory. The screen only renders immutable snapshots and forwards
Back, retry, refresh and alert-dismiss callbacks. ViewModels remain independent
of Composable functions, while the domain remains independent of Android.

The graph adds one direct dependency: Navigation Compose 2.9.5, compatible with
the existing toolchain. It handles back-stack saved state, system Back and
destination ViewModel ownership rather than adding custom lifecycle machinery.
The existing Kotlin serialization plugin provides typed navigation arguments.
See the official [Navigation component guide](https://developer.android.com/guide/navigation)
and [release notes](https://developer.android.com/jetpack/androidx/releases/navigation#2.9.5).

## City handoff and lifecycle

RecommendationsDestination contains the selected city's ID, name, country,
nullable region, latitude, longitude and nullable time zone. These few scalar
values are sufficient to reconstruct City exactly; a city database is not yet
available to resolve an ID alone. Serialization belongs to this presentation
route, not the domain model. No forecast data or service objects are navigation
arguments. Tests cover precision, nullable fields and special characters.

Search and recommendations each use their own NavBackStackEntry ViewModelStore.
The search entry stays beneath recommendations. Popping recommendations clears
its ViewModel and cancels viewModelScope; it does not recreate or refetch search.
Selecting another city creates a new destination with that city's coordinates
and time zone. The application-owned AppContainer and HTTP client are reused.

Saved-back-stack restoration is tested with the existing ViewModelStore retained.
Persisting loaded forecasts/search results across process death is not added.

## Refresh and cancellation

ActivityRecommendationsUiState separates content status from isRefreshing and
showRefreshError. Refresh does not replace Results with Loading. A successful
refresh replaces the rows, or becomes Empty for an empty forecast; failure keeps
the exact previous Results object and raises a dismissible AlertDialog.
The next refresh clears an earlier alert. Repeated refresh gestures during an
active refresh are ignored. A toolbar Refresh button provides an accessible
alternative to the gesture, and initial error/empty states offer a regular-load
retry action.

Every new load cancels its predecessor and advances a request version. Completion
checks both coroutine activity and request identity before publishing state.
CancellationException is rethrown; cancellation restores stable content and
clears the refresh indicator without displaying failure. ViewModelStore clearing
also cancels an in-flight load/refresh. Tests include dependencies that return or
fail late after cancellation, so an old result cannot overwrite a newer one.

Material 3 PullToRefreshBox wraps a scrollable LazyColumn. Its indicator reflects
the ViewModel's isRefreshing value. The list remains usable during refresh, and
rows retain stable activity IDs. See [Material pull-to-refresh](https://developer.android.com/develop/ui/compose/components/pull-to-refresh).

## Presentation and accessibility

Titles, score formatting, date labels and UI messages use string resources.
Domain explanations pass through unchanged, matching the existing iOS contract.
The iOS "EEE d MMM" date template is resolved using Android's locale-specific
best date pattern. LocalDate formats a calendar date without time-zone conversion,
so the day cannot shift when the device is elsewhere. Empty dates show "Not
available"; malformed dates display their original value, matching the fallback.

Each recommendation card combines its title, score, explanation and day for
accessibility. Tags use stable raw activity IDs, including
activityRecommendations.row.skiing and activityRecommendations.row.surfing.
The list, loading/refresh indicators, empty/error states, toolbar actions, retry
and refresh alert all have dedicated tags. The city title is a heading and
status messages announce changes politely. Material theme colors support system
light/dark appearance. Eight network-free previews cover loading, results,
empty and error in both appearances.

## Swift and Kotlin learning notes

| iOS concept | Android equivalent used here |
| --- | --- |
| NavigationStack / NavigationLink | NavHost, typed serializable destinations and navigate/popBackStack |
| A destination's @State ViewModel | A ViewModel owned by its NavBackStackEntry; the search entry remains retained below it |
| .task | LaunchedEffect requests an initial load; viewModelScope owns the actual task until the destination is cleared |
| .refreshable | PullToRefreshBox sends onRefresh and displays the StateFlow refresh flag |
| .alert with a Boolean binding | AlertDialog reads showRefreshError and forwards dismiss events to the ViewModel |
| @Observable + @MainActor | Immutable StateFlow snapshots updated by Main-thread ViewModel actions and viewModelScope |
| Task.checkCancellation() | ensureActive() plus request-version checks; CancellationException is rethrown |
| DateFormatter templates and GMT parsing | Locale-specific pattern plus LocalDate, preserving date-only semantics without a time-zone shift |

Sealed statuses make rendering exhaustive. data-class copy creates the next
snapshot without mutating existing rows. remember caches the factory/date
pattern; LaunchedEffect is keyed to the ViewModel. These UI mechanisms do not
move business logic out of the existing use case.

## Files created or changed

Created under app/src/main/java/com/example/weatheractivities/presentation/recommendations:

- ActivityRecommendationsUiState.kt
- ActivityRecommendationRowUiModel.kt
- ActivityRecommendationsViewModel.kt
- ActivityRecommendationsRoute.kt
- ActivityRecommendationsScreen.kt
- ActivityRecommendationsPreviews.kt
- RecommendationsDestination.kt

Created tests under the corresponding presentation/recommendations packages:

- src/test: ActivityRecommendationsViewModelTest.kt, RecommendationPresentationTest.kt
- src/androidTest: ActivityRecommendationsScreenTest.kt, RecommendationsNavigationTest.kt

Changed presentation/WeatherActivitiesApp.kt for the graph, strings.xml for the
new UI text, app/build.gradle.kts and gradle/libs.versions.toml for Navigation.
Updated project/layer/test README files and added this document. Existing search
sources, all previous tests, scoring and data/networking code remain unchanged.

## Automated verification

The combined assembleDebug, testDebugUnitTest, lintDebug, assembleDebugAndroidTest
and connectedDebugAndroidTest run passed in 1 minute 35 seconds on 15 November
2026. The emulator was Medium_Phone_API_36.1, Android API 36.

| Suite | Existing | New | Executed / passed |
| --- | ---: | ---: | ---: |
| JVM | 142 | 31 (24 ViewModel + 7 presentation/navigation-value tests) | 173 / 173 |
| Compose emulator | 16 | 17 (13 screen + 4 navigation tests) | 33 / 33 |

All counts come from JUnit XML: zero failures, errors or skips. Automated tests
use fake repositories/services or the existing local HTTP tests, never live
Open-Meteo. UI tests cover pull gestures, the accessible refresh button, alert
dismissal, preserved rows, full navigation, both Back actions, cancellation on
Back, another city's coordinates/time zone and saved-back-stack restoration.

Debug APK and Compose test APK builds passed. Lint passed with zero errors and
17 version-update warnings (16 existing plus Navigation's version advisory).
No lint checks were suppressed and no toolchain upgrade was attempted.

## Live emulator verification

The debug APK was installed and cold-launched on the running emulator. Searching
London against live Open-Meteo returned UK, Canadian and other city matches.
Selecting London, England, United Kingdom opened recommendations with outdoor
sightseeing 85 (Wed 18 Nov), surfing 85 (Sun 15 Nov), indoor sightseeing 65
(Sun 15 Nov) and skiing 20 (Sun 15 Nov). All four cards were visually inspected,
including scrolling to the last card, with readable scores, explanations and days.
These are observed live values, not deterministic test fixtures.

A real downward swipe displayed the refresh indicator while the existing cards
remained visible and the Refresh button was disabled. The refreshed results
then loaded successfully. Toolbar Back returned to City Search; the UI hierarchy
confirmed the text field still contained London and both UK and Canadian London
results were retained. Automated navigation tests also cover system Back.

Screenshots and hierarchy dumps are in app/build/phase5-smoke/:
search-results, recommendations, refreshed, recommendations-bottom and
back-to-search (.png/.xml), plus refreshing.png showing the in-flight state.

## Remaining scope

SHA-256 comparison against the pre-task snapshot confirmed all 53 inspected iOS
files were unchanged, with no additions or removals; read-only Git status was
clean. Android's existing test files, domain/scoring, data, networking, AppContainer
and search production sources also matched their pre-task hashes. Changes are
limited to the recommendations feature/tests, app navigation, strings, dependency
declarations and documentation. No Android files were removed.

There are no failing Phase 5 checks. The 17 lint warnings are dependency/toolchain
version advisories. Persistent search/forecast restoration after process death,
Room and offline fallback remain deferred. No scoring rules, repositories or
network services were changed. No commits or pushes were made. Work stops after
Phase 5; broader Phase 6 work and Phase 7 persistence have not been started.
