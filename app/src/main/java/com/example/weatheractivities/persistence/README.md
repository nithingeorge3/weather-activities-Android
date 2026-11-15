# Persistence — Phase 7

ForecastCache exposes suspend load/save operations using domain ForecastDay values
and java.time.Instant. CachedForecast contains the days and fetch timestamp.
ForecastCacheKey preserves the iOS unsigned Double bit patterns and time-zone
string (null becomes auto), so nearby coordinates and zones never share entries.

ForecastCacheStore serializes a private storage model using the existing Kotlin
serialization dependency. Domain models have no Room/serialization annotations.
CachedForecastEntity stores one JSON payload and epoch-millisecond timestamp per
primary key. CachedForecastDao uses suspend queries and an atomic @Upsert.
ForecastDatabase is schema version 1, exported to app/schemas/, and stores data in
forecast-cache.db. No migration or destructive fallback is configured.

The store lazily obtains its DAO on Dispatchers.IO. This defers database creation
and first opening until a cache operation, outside application startup. The
repository treats cache exceptions as best effort but always rethrows cancellation.
Room performs asynchronous queries; serialization and provider initialization
also stay off the main thread. The application owns one store/database lifetime.

Freshness and REGULAR/REFRESH policy live in RemoteWeatherRepository. The cache
store does not evict or silently repair corrupt/expired entries. A later successful
network save replaces that key. See docs/PHASE_7_PERSISTENCE.md for verification.
