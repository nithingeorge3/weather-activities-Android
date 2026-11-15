# Repository interfaces

WeatherRepository describes forecast retrieval using coordinates, nullable
timeZoneId and the required ForecastLoadPolicy. CityRepository describes search.
Both expose suspending functions returning domain values. Implementations live
in data.repository and are injected through constructors. Domain callers depend
on these contracts rather than Retrofit or Room.
