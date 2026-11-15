package com.example.weatheractivities.data.repository

import com.example.weatheractivities.data.mapper.toDomain
import com.example.weatheractivities.data.mapper.InconsistentForecastDataException
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.domain.repository.WeatherRepository
import com.example.weatheractivities.networking.ForecastService
import com.example.weatheractivities.persistence.ForecastCache
import com.example.weatheractivities.persistence.ForecastCacheKey
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Network first; only REGULAR may fall back to a fresh, nonempty persisted forecast. */
class RemoteWeatherRepository(
    private val service: ForecastService,
    private val cache: ForecastCache? = null,
    private val cacheMaxAge: Duration = Duration.ofHours(6),
    private val now: () -> Instant = Instant::now,
) : WeatherRepository {
    override suspend fun getForecast(
        latitude: Double,
        longitude: Double,
        timeZoneId: String?,
        policy: ForecastLoadPolicy,
    ): List<ForecastDay> {
        val key = ForecastCacheKey.make(latitude, longitude, timeZoneId)
        try {
            val response = service.getForecast(latitude, longitude, timeZoneId)
            currentCoroutineContext().ensureActive()
            val days = response.toDomain()
            if (days.isNotEmpty() && cache != null) {
                try {
                    cache.save(days, key, now())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Persistence is best effort: valid network data remains usable.
                }
            }
            currentCoroutineContext().ensureActive()
            return days
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (invalid: InconsistentForecastDataException) {
            // Match iOS: inconsistent parallel arrays must never be hidden by cached data.
            throw invalid
        } catch (networkFailure: Exception) {
            currentCoroutineContext().ensureActive()
            if (policy != ForecastLoadPolicy.REGULAR || cache == null) throw networkFailure
            val cached = try {
                cache.load(key)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            currentCoroutineContext().ensureActive()
            if (cached != null) {
                val age = Duration.between(cached.fetchedAt, now())
                if (!age.isNegative && age <= cacheMaxAge && cached.days.isNotEmpty()) {
                    return cached.days
                }
            }
            throw networkFailure
        }
    }
}
