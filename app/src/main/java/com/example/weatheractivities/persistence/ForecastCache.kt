package com.example.weatheractivities.persistence

import com.example.weatheractivities.domain.model.ForecastDay
import java.time.Instant

data class CachedForecast(val days: List<ForecastDay>, val fetchedAt: Instant)

/** Persistence boundary; freshness and loading policy belong to WeatherRepository. */
interface ForecastCache {
    suspend fun load(key: String): CachedForecast?
    suspend fun save(forecast: List<ForecastDay>, key: String, fetchedAt: Instant)
}

object ForecastCacheKey {
    /** Match Swift Double.bitPattern, including signed zero, without rounding coordinates. */
    fun make(latitude: Double, longitude: Double, timeZoneId: String?): String =
        "${java.lang.Long.toUnsignedString(latitude.toRawBits())}|" +
            "${java.lang.Long.toUnsignedString(longitude.toRawBits())}|${timeZoneId ?: "auto"}"
}
