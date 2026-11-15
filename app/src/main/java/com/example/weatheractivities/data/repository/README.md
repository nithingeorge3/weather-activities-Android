# Repository implementations — Phases 3 and 7

RemoteCityRepository maps CityService results into City domain values.
RemoteWeatherRepository still implements the existing WeatherRepository contract.
Both policies fetch ForecastService data first, validate parallel arrays and map
nullable weather fields without changing their order or limiting their count.

Nonempty successful forecasts are saved through the injected ForecastCache.
Failed saves never hide valid network data. REGULAR may recover from a network
failure using a nonempty cache aged zero through six hours inclusive. Future or
expired timestamps, missing/corrupt entries and cache read errors preserve the
original network exception. REFRESH never reads cached data on failure.
Cancellation and inconsistent API arrays never trigger cache fallback.

The nullable cache constructor default keeps network-only tests/composition valid;
the actual Application injects the Room ForecastCacheStore through AppContainer.
The injectable clock and maximum age make expiration boundaries deterministic.
