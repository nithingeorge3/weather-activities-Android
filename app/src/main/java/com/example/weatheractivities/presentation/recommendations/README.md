# Recommendations — Phases 5–6

The route obtains a navigation-entry ViewModel with the selected City and the
real GetActivityRecommendationsUseCase from AppContainer. It collects immutable
StateFlow with lifecycle awareness. The screen renders loading, results, empty
and error states and forwards Back, retry, refresh and alert-dismiss events.

Domain order, scores and explanations pass through unchanged. Row models map
activity titles and format date-only values for the user's locale. All four cards
have stable accessibility/test identifiers. Light/dark previews use fake state.

Initial/retry loads use REGULAR; pull-to-refresh and the accessible Refresh button
use REFRESH. Existing rows stay visible while refreshing and after a failure,
with a dismissible alert. Cancellation is rethrown without presenting an error,
and stale requests cannot overwrite newer results. Back preserves search state.

See docs/PHASE_5_RECOMMENDATIONS.md at the project root for the architecture,
Swift/Kotlin learning notes, test inventory and live emulator verification.

Phase 6 constrains long toolbar city titles to one ellipsized line while keeping
the full accessible heading. Regression tests cover large text and merged dark
card semantics; see docs/PHASE_6_QUALITY.md.
