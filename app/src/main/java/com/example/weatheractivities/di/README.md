# Manual dependency injection — Phases 3–7

WeatherActivitiesApplication lazily owns one AppContainer. The container builds
services, repositories and use cases through constructors. MainActivity passes
it to WeatherActivitiesApp, which owns the search/recommendations NavHost.
CitySearchViewModel.factory receives SearchCitiesUseCase, and
ActivityRecommendationsViewModel.factory receives the selected City and
GetActivityRecommendationsUseCase. Each ViewModel belongs to its navigation entry.

The application keeps the HTTP client/container across Activity recreation;
the retained search entry keeps query and results when navigating Back as well
as across configuration changes. Popping recommendations clears that ViewModel
and cancels its work. Creating
the container sends no requests. No DI framework or global service locator is
needed. Tests supply fake repositories or services and use local HTTP servers.

Phase 7: the Application passes a ForecastCacheStore to AppContainer, which injects
it into the existing RemoteWeatherRepository. The store's lazy DAO provider builds
ForecastDatabase only on first cache access on IO; construction/open failures
are isolated by the repository, so city search/startup and valid API results work
without storage. Tests can omit the optional cache or inject a fake/in-memory store.
