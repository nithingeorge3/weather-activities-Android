package com.example.weatheractivities.persistence

import com.example.weatheractivities.domain.model.ForecastDay
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The provider defers Room construction until IO access, keeping startup independent of storage. */
class ForecastCacheStore(daoProvider: () -> CachedForecastDao) : ForecastCache {
    private val dao by lazy(daoProvider)

    override suspend fun load(key: String): CachedForecast? = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val entity = dao.load(key) ?: return@withContext null
        val days = Json.decodeFromString<List<StoredForecastDay>>(entity.payload).map { it.toDomain() }
        currentCoroutineContext().ensureActive()
        CachedForecast(days, Instant.ofEpochMilli(entity.fetchedAtEpochMillis))
    }

    override suspend fun save(forecast: List<ForecastDay>, key: String, fetchedAt: Instant) =
        withContext(Dispatchers.IO) {
            currentCoroutineContext().ensureActive()
            val payload = Json.encodeToString(forecast.map { StoredForecastDay.from(it) })
            currentCoroutineContext().ensureActive()
            dao.save(CachedForecastEntity(key, payload, fetchedAt.toEpochMilli()))
            currentCoroutineContext().ensureActive()
        }
}

// Keep storage serialization out of the domain and independent of the API's parallel arrays.
@Serializable
private data class StoredForecastDay(
    val date: String,
    val temperatureMax: Double?,
    val temperatureMin: Double?,
    val precipitationSum: Double?,
    val precipitationProbabilityMax: Int?,
    val snowfallSum: Double?,
    val windSpeedMax: Double?,
    val weatherCode: Int?,
) {
    fun toDomain() = ForecastDay(
        date, temperatureMax, temperatureMin, precipitationSum,
        precipitationProbabilityMax, snowfallSum, windSpeedMax, weatherCode,
    )

    companion object {
        fun from(day: ForecastDay) = StoredForecastDay(
            day.date, day.temperatureMax, day.temperatureMin, day.precipitationSum,
            day.precipitationProbabilityMax, day.snowfallSum, day.windSpeedMax, day.weatherCode,
        )
    }
}
