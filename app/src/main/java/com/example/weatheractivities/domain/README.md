# Domain — Phases 2 and 3

Kotlin/JVM models, repository interfaces and use cases live here.
Weather scoring is unchanged from Phase 2; City, CityRepository and
SearchCitiesUseCase add city-search validation in Phase 3.
No Android, Compose, Retrofit, serialization or Room imports belong here.
The scoring contract is recorded in the root docs/SCORING_PARITY.md.
Coroutine primitives support cancellation; JVM character boundaries support
search validation without depending on an Android API.
