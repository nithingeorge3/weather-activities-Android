# Data — Phases 3 and 7

RemoteCityRepository and RemoteWeatherRepository implement domain interfaces
using constructor-injected services and mapper extension functions.
DTOs describe API payloads; repositories return only domain models.
Both forecast policies fetch remote data on every call. The weather repository
uses the persistence ForecastCache contract for best-effort saving and a six-hour
REGULAR fallback. REFRESH failures and cancellation propagate. Cache behavior
never changes scoring, API parameters, or nullable-field mapping.
