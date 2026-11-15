# City search — Phases 4–6

CitySearchRoute obtains CitySearchViewModel using a constructor-injected factory
and collects immutable StateFlow with collectAsStateWithLifecycle.
CitySearchScreen renders state and forwards query, Search and city-selection
callbacks. CityRowUiModel retains the complete City for the recommendations
destination, including coordinates and time zone. The ViewModel is scoped to
the search navigation entry, which stays retained while viewing recommendations;
Back returns to the same query and results without a new search request.

Search is explicit (button or keyboard), uses shared domain validation, cancels
the preceding job and guards every completion against stale requests.
viewModelScope cancels work when the ViewModel is cleared. Editing the field
does not trigger a request or clear existing results, matching iOS.

The five states and iOS row formatting are covered by JVM and instrumented
Compose tests. All user-facing static strings are resources; previews use fake
state in light and dark themes. See docs/PHASE_4_CITY_SEARCH.md at the project root.

Phase 6 puts the form, messages and results in a single LazyColumn. This keeps
all content reachable on short screens with large fonts or an open keyboard.
There are no nested vertical scroll containers. Regression tests use a short
viewport at 200% font size; see docs/PHASE_6_QUALITY.md.
