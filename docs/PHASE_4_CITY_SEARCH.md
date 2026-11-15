# Phase 4: City Search

The app opens directly to City Search. It retains the Phase 1 Activity, Material 3
theme, edge-to-edge setup and Scaffold. The static introduction has been replaced
with the actual search feature. No dependency, Gradle module, scoring rule,
networking implementation or existing test was changed.

## Flow and ownership

```text
WeatherActivitiesApplication → AppContainer → SearchCitiesUseCase
MainActivity → WeatherActivitiesApp → CitySearchRoute
                                      ↓ ViewModel factory
                                CitySearchViewModel
                                      ↓ StateFlow
                                CitySearchScreen
                                      ↑ query / search actions
                                      → onCitySelected(complete City)
```

The Application lazily owns the container, reusing services across Activity
recreation. The route gets an Activity-scoped ViewModel through its factory and
collects its StateFlow using collectAsStateWithLifecycle. The screen only renders
state and forwards callbacks; it never calls a repository or starts networking.

CitySearchUiState contains the typed query and a sealed status: Idle, Loading,
Results, Empty or Error. Only the ViewModel can write its MutableStateFlow;
callers receive a read-only StateFlow. State changes replace data-class values
with copy(), and query changes preserve the current status. This follows the
iOS behavior: typing alone neither searches nor clears displayed results.

Both button and keyboard actions check canSearch. The domain's existing trimming
and character-counting logic was extracted into a shared isValidQuery function,
so button enablement and execution use the same rule. No search validation rule
changed; all 11 original search-use-case tests remain unchanged and pass.
The typed text is preserved while the use case submits the trimmed query.

## Cancellation and repeated searches

Every valid Search cancels the previous Job, advances a request version and sets
Loading. Work runs in viewModelScope. Success first checks coroutine cancellation
and then the request version before publishing Results or Empty. Failure checks
cancellation before publishing Error. The checks also cover fakes or callbacks
that ignore cancellation and finish late.

CancellationException is rethrown. A current cancelled request returns to Idle;
an older cancelled request cannot reset the newer request's state. Cancellation
never becomes a user-visible error. Search stays available for valid input during
Loading, allowing an explicit replacement search. The screen hides the keyboard
on a valid submission. ViewModel clearing cancels in-flight work automatically.

ViewModel actions are marked @MainThread and are invoked by Compose on the main
thread; viewModelScope uses Main. This is a convention plus tooling annotation,
not Swift actor isolation. Retrofit performs asynchronous HTTP work. Tests replace
Main with a deterministic test dispatcher rather than relying on timing sleeps.

The ViewModel retains query/results through configuration changes. Restoring
search state after process death is not implemented in this phase.

## Rendering, selection and accessibility

The screen uses Material 3 typography/colors, an OutlinedTextField, explicit
Search button, loading indicator and LazyColumn. Idle/empty/error messages and
field labels/hints match the iOS flow. Error descriptions use the exception's
localized message with a resource-backed fallback when absent. City subtitles
join nonempty region and country with a comma, preserving iOS order.

CityRowUiModel retains the original City rather than reconstructing it from
display strings. onCitySelected receives ID, name, region, country, coordinates
and nullable time zone unchanged. WeatherActivitiesApp exposes that callback for
Phase 5; its current default action acknowledges selection with a Snackbar.
There is no recommendations destination or fabricated recommendations data.

Stable tags include citySearch.input, citySearch.searchButton,
citySearch.resultsList, citySearch.city.<id>, citySearch.loading,
citySearch.idle, citySearch.empty and citySearch.error. LazyColumn keys include
position alongside the ID so duplicate API IDs can render without a crash.
Rows merge their name/subtitle semantics through the clickable parent, expose a
button role and a localized selection action label. The title is a heading;
status content has polite live-region announcements. Input labeling and hint
text remain available to accessibility services. Material components provide
touch targets and the existing theme follows system light/dark appearance.

Eight network-free previews cover initial, results, empty and error states in
both light and dark appearance. UI test data includes the two London rows from
the iOS snapshot (England/United Kingdom and Ontario/Canada).

## Swift and Kotlin/Compose concepts

| Swift | Phase 4 Android equivalent |
| --- | --- |
| SwiftUI View / body | @Composable function renders supplied state; Compose re-executes affected UI when observed state changes |
| @Observable | ViewModel exposes immutable snapshots through StateFlow; the route collects them into Compose state |
| SwiftUI @State | remember { mutableStateOf(...) } owns local Compose state, used by UI test harnesses; remember alone does not survive Activity recreation |
| @Bindable | State flows down and callbacks flow up: query/onQueryChanged and status/onSearch replace direct two-way model bindings |
| Swift Task | A coroutine launch returns a Job; cancel() requests cancellation, and suspending operations/checks cooperate |
| @MainActor | Main-thread UI callbacks and viewModelScope's Main dispatcher serialize updates; @MainThread documents/enables tooling checks but is not actor isolation |
| NavigationLink | onCitySelected(City) exposes the navigation event; a Phase 5 destination will consume the complete City |
| XCUITest | Compose UI tests find semantic nodes by test tags, input text, invoke IME actions and assert rendered state on an emulator |

Kotlin sealed interfaces make the when over statuses exhaustive. data object
represents singleton statuses; data classes hold results/error values. copy()
creates the next UI snapshot. Function parameters such as (City) -> Unit carry
events without coupling the screen to its ViewModel. by delegates collected
Compose state; remember retains objects such as the factory and Snackbar host
across recomposition. rememberCoroutineScope is used only for UI Snackbar work,
while networking stays in viewModelScope.

The approach follows Android's [state-hoisting guidance](https://developer.android.com/develop/ui/compose/state-hoisting),
[lifecycle-aware coroutine collection](https://developer.android.com/topic/libraries/architecture/coroutines)
and [Compose testing APIs](https://developer.android.com/static/develop/ui/compose/images/compose-testing-cheatsheet.pdf).

## Files

Created under app/src/main/java/com/example/weatheractivities:

- WeatherActivitiesApplication.kt
- presentation/citysearch/CityRowUiModel.kt
- presentation/citysearch/CitySearchUiState.kt
- presentation/citysearch/CitySearchViewModel.kt
- presentation/citysearch/CitySearchRoute.kt
- presentation/citysearch/CitySearchScreen.kt
- presentation/citysearch/CitySearchPreviews.kt

Created tests:

- app/src/test/java/com/example/weatheractivities/presentation/citysearch/CitySearchViewModelTest.kt
- app/src/androidTest/java/com/example/weatheractivities/presentation/citysearch/CitySearchScreenTest.kt

Modified MainActivity.kt, presentation/WeatherActivitiesApp.kt, the manifest and
strings.xml for application integration. SearchCitiesUseCase.kt shares its
existing validation without changing the contract. Updated README files in the
project root, presentation/citysearch, di, src/test and src/androidTest, and added
this document. Existing theme, Gradle configuration, data/networking code,
weather domain and all 117 previous tests are preserved.

## Verification

JVM tests: 142 executed and passed, with zero failures/errors/skips. This includes
all 48 Phase 2 scoring tests, all 69 Phase 3 tests and 25 new ViewModel tests.
Coverage includes validation, iOS row formatting, loading/empty/error states,
explicit submission, query retention, repeated searches, cancellation, late
success/failure rejection and ViewModelStore retention/clearing.

All 16 Compose tests compiled and executed successfully on the running
Medium_Phone_API_36.1 emulator (Android API 36): zero failures/errors/skips, as
confirmed by the instrumented JUnit XML. Coverage includes every requested UI
state, button/IME validation, full-field selection, optional city details,
duplicate IDs, dark theme and the real route/ViewModel with a fake repository.
There are no live requests in automated tests.

The combined debug build, JVM suite, lint, instrumented test compilation and
connected test execution passed in 1 minute 16 seconds. The first offline
connected-test attempt stopped before executing tests because a Gradle UTP
runner component was not cached; the online retry downloaded it and succeeded.
This added no application dependency. Lint has zero errors and the same 16
version-update warnings as Phase 3; the obsolete introduction string was removed
after lint identified it as unused. No lint checks were suppressed.

Manual smoke testing installed and cold-launched the debug APK, confirmed the
initial disabled button, entered London and used the Search button against live
Open-Meteo. The loading spinner and results were observed, including England /
United Kingdom and Ontario / Canada. The visible IME Search action also submitted
successfully, cleared input focus and returned results. The temporary emulator
keyboard preference was restored to its original value. Screenshots were visually
reviewed at the emulator's existing enlarged text setting.

Artifacts:

- Debug APK: app/build/outputs/apk/debug/app-debug.apk
- JVM report: app/build/reports/tests/testDebugUnitTest/index.html
- Compose report: app/build/reports/androidTests/connected/debug/index.html
- Lint report: app/build/reports/lint-results-debug.html
- Smoke screenshots/hierarchy captures: app/build/phase4-smoke/

Integrity verification: all 53 iOS files in the SHA-256 snapshot matched the
pre-task contents (excluding Git metadata and .DS_Store); no files were added or
removed, and read-only Git status remained clean. All pre-existing Android test
files, scoring sources, networking/repository implementations, Gradle files and
theme matched their pre-task hashes. The only domain edit shares the existing
search-validation code. The source/documentation inventory totals 10 new and
10 modified files, all inside the existing Android directory.

No unresolved Phase 4 build or test failure remains. Recommendations navigation,
Room/offline support and process-death restoration are not implemented. Swift
tests were not run. No commits or pushes were made; stop after Phase 4.
