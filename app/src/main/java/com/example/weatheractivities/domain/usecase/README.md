# Use cases

GetActivityRecommendationsUseCase owns scoring, best-day selection, explanations
and ordering through WeatherRepository. Its Phase 2 implementation is unchanged.
SearchCitiesUseCase trims surrounding whitespace/newlines, requires at least two
characters, and forwards the query and results through CityRepository.
Exceptions and cancellation propagate. See the root docs/SCORING_PARITY.md and
docs/PHASE_3_NETWORKING.md for contracts and learning notes.
