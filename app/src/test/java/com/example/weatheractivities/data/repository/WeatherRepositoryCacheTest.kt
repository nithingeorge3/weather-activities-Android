package com.example.weatheractivities.data.repository

import com.example.weatheractivities.data.dto.DailyForecastDto
import com.example.weatheractivities.data.dto.ForecastResponseDto
import com.example.weatheractivities.data.mapper.InconsistentForecastDataException
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.forecastDto
import com.example.weatheractivities.networking.ForecastService
import com.example.weatheractivities.persistence.CachedForecast
import com.example.weatheractivities.persistence.ForecastCache
import com.example.weatheractivities.persistence.ForecastCacheKey
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.*
import org.junit.Test

class WeatherRepositoryCacheTest {
    private val instant = Instant.ofEpochSecond(1_800_000_000)
    // Same independently specified fields as iOS ForecastSuccess / cache test fixtures.
    private val expected = listOf(ForecastDay("2026-11-15", 12.5, 6.2, 3.0, 60, 0.0, 18.0, 61))
    private val events = mutableListOf<String>()
    private val cache = FakeCache()
    private val service = FakeService()
    private var now = instant
    private val repository = RemoteWeatherRepository(service, cache, now = { now })
    private val key = ForecastCacheKey.make(51.5, -0.12, "Europe/London")

    @Test fun bothPoliciesFetchNetworkThenSaveWithoutReadingCache() = runTest {
        cache.entries[key] = CachedForecast(listOf(ForecastDay("old")), instant)
        for (policy in ForecastLoadPolicy.entries) {
            events.clear()
            assertEquals(expected, fetch(policy))
            assertEquals(listOf("network", "save"), events)
            assertEquals(CachedForecast(expected, instant), cache.entries[key])
        }
    }

    @Test fun laterSuccessUpdatesPayloadAndTimestamp() = runTest {
        fetch()
        now = instant.plusSeconds(3600)
        service.response = forecastDto().copy(daily = forecastDto().daily.copy(temperatureMax = listOf(22.5)))
        fetch(ForecastLoadPolicy.REFRESH)
        assertEquals(CachedForecast(expected.map { it.copy(temperatureMax = 22.5) }, now), cache.entries[key])
        assertEquals(1, cache.entries.size)
    }

    @Test fun regularFallsBackAtZeroAndExactlySixHoursInclusive() = runTest {
        service.failure = IOException("offline")
        for (age in listOf(Duration.ZERO, Duration.ofHours(5), Duration.ofHours(6))) {
            events.clear()
            cache.entries[key] = CachedForecast(expected, instant.minus(age))
            assertEquals(expected, fetch())
            assertEquals(listOf("network", "load"), events)
        }
    }

    @Test fun expiredCachePropagatesOriginalNetworkError() = runTest {
        val failure = IOException("offline")
        service.failure = failure
        for (age in listOf(Duration.ofHours(6).plusMillis(1), Duration.ofHours(7))) {
            cache.entries[key] = CachedForecast(expected, instant.minus(age))
            assertSame(failure, expectFailure<IOException> { fetch() })
        }
    }

    @Test fun futureTimestampIsRejected() = runTest {
        val failure = IOException("offline")
        service.failure = failure
        cache.entries[key] = CachedForecast(expected, instant.plusMillis(1))
        assertSame(failure, expectFailure<IOException> { fetch() })
    }

    @Test fun emptyAndMissingCachePropagateOriginalNetworkError() = runTest {
        val failure = IOException("offline")
        service.failure = failure
        assertSame(failure, expectFailure<IOException> { fetch() })
        cache.entries[key] = CachedForecast(emptyList(), instant)
        assertSame(failure, expectFailure<IOException> { fetch() })
    }

    @Test fun refreshFailureDoesNotReadOrOverwriteValidCache() = runTest {
        fetch()
        events.clear()
        val failure = IOException("offline")
        service.failure = failure
        assertSame(failure, expectFailure<IOException> { fetch(ForecastLoadPolicy.REFRESH) })
        assertEquals(listOf("network"), events)
        assertEquals(CachedForecast(expected, instant), cache.entries[key])
    }

    @Test fun emptyNetworkSuccessDoesNotSaveOrFallBack() = runTest {
        fetch()
        events.clear()
        service.response = ForecastResponseDto(DailyForecastDto(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(),
        ))
        assertEquals(emptyList<ForecastDay>(), fetch())
        assertEquals(listOf("network"), events)
        assertEquals(CachedForecast(expected, instant), cache.entries[key])
    }

    @Test fun inconsistentNetworkArraysNeverUseValidCache() = runTest {
        fetch()
        service.response = forecastDto().copy(daily = forecastDto().daily.copy(windSpeedMax = emptyList()))
        for (policy in ForecastLoadPolicy.entries) {
            events.clear()
            expectFailure<InconsistentForecastDataException> { fetch(policy) }
            assertEquals(listOf("network"), events)
        }
        assertEquals(CachedForecast(expected, instant), cache.entries[key])
    }

    @Test fun decodingFailureCanUseCacheAsInIos() = runTest {
        fetch()
        service.failure = SerializationException("invalid response JSON")
        assertEquals(expected, fetch())
    }

    @Test fun cacheSaveFailureDoesNotHideNetworkSuccessOrReadOldData() = runTest {
        cache.saveFailure = IOException("disk full")
        for (policy in ForecastLoadPolicy.entries) {
            events.clear()
            assertEquals(expected, fetch(policy))
            assertEquals(listOf("network", "save"), events)
        }
    }

    @Test fun cacheLoadFailurePreservesOriginalNetworkError() = runTest {
        val failure = IOException("offline")
        service.failure = failure
        for (cacheError in listOf(IOException("unavailable database"), SerializationException("corrupt payload"))) {
            cache.loadFailure = cacheError
            assertSame(failure, expectFailure<IOException> { fetch() })
        }
    }

    @Test fun differentCoordinatesAndTimezonesCannotUseAnotherCacheEntry() = runTest {
        fetch()
        val failure = IOException("offline")
        service.failure = failure
        for ((latitude, longitude, zone) in listOf(
            Triple(51.50000001, -0.12, "Europe/London"),
            Triple(51.5, -0.12000001, "Europe/London"),
            Triple(51.5, -0.12, "America/Toronto"), Triple(51.5, -0.12, null),
        )) {
            assertSame(failure, expectFailure<IOException> {
                repository.getForecast(latitude, longitude, zone, ForecastLoadPolicy.REGULAR)
            })
        }
    }

    @Test fun fallbackPreservesNullableFieldsAndOriginalDayOrderBeyondSevenDays() = runTest {
        val days = List(8) { ForecastDay("2026-11-${22 - it}") }
        cache.entries[key] = CachedForecast(days, instant)
        service.failure = IOException("offline")
        assertEquals(days, fetch())
    }

    @Test fun configuredCacheLifetimeIsRespected() = runTest {
        cache.entries[key] = CachedForecast(expected, instant.minusSeconds(3601))
        service.failure = IOException("offline")
        val shorter = RemoteWeatherRepository(service, cache, Duration.ofHours(1)) { instant }
        expectFailure<IOException> { shorter.getForecast(51.5, -0.12, "Europe/London", ForecastLoadPolicy.REGULAR) }
        Unit
    }

    @Test fun networkCancellationNeverAccessesCache() = runTest {
        cache.entries[key] = CachedForecast(expected, instant)
        val cancelled = CancellationException("network cancelled")
        service.failure = cancelled
        assertSame(cancelled, expectFailure<CancellationException> { fetch() })
        assertEquals(listOf("network"), events)
    }

    @Test fun cacheSaveCancellationPropagatesWithoutFallback() = runTest {
        val cancelled = CancellationException("save cancelled")
        cache.saveFailure = cancelled
        assertSame(cancelled, expectFailure<CancellationException> { fetch() })
        assertEquals(listOf("network", "save"), events)
    }

    @Test fun cacheLoadCancellationPropagatesInsteadOfNetworkError() = runTest {
        service.failure = IOException("offline")
        val cancelled = CancellationException("load cancelled")
        cache.loadFailure = cancelled
        assertSame(cancelled, expectFailure<CancellationException> { fetch() })
    }

    @Test fun cancelledNetworkCannotFallBackEvenIfDependencyThrowsOrdinaryError() = runTest {
        cache.entries[key] = CachedForecast(expected, instant)
        service.onFetch = { currentCoroutineContext().cancel(); throw IOException("late error") }
        var returned = false
        val job = launch { fetch(); returned = true }
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(returned)
        assertEquals(listOf("network"), events)
    }

    @Test fun cancelledSaveCannotReturnSuccessEvenIfCacheSwallowsCancellation() = runTest {
        cache.onSave = { currentCoroutineContext().cancel() }
        var returned = false
        val job = launch { fetch(); returned = true }
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(returned)
        assertEquals(listOf("network", "save"), events)
    }

    @Test fun cancelledLoadCannotReturnCachedDataEvenIfCacheSwallowsCancellation() = runTest {
        cache.entries[key] = CachedForecast(expected, instant)
        service.failure = IOException("offline")
        cache.onLoad = { currentCoroutineContext().cancel() }
        var returned = false
        val job = launch { fetch(); returned = true }
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(returned)
    }

    private suspend fun fetch(policy: ForecastLoadPolicy = ForecastLoadPolicy.REGULAR) =
        repository.getForecast(51.5, -0.12, "Europe/London", policy)

    private inner class FakeService : ForecastService {
        var response = forecastDto()
        var failure: Exception? = null
        var onFetch: suspend () -> Unit = {}
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?): ForecastResponseDto {
            events += "network"
            onFetch()
            failure?.let { throw it }
            return response
        }
    }

    private inner class FakeCache : ForecastCache {
        val entries = mutableMapOf<String, CachedForecast>()
        var saveFailure: Exception? = null
        var loadFailure: Exception? = null
        var onSave: suspend () -> Unit = {}
        var onLoad: suspend () -> Unit = {}
        override suspend fun load(key: String): CachedForecast? {
            events += "load"
            onLoad()
            loadFailure?.let { throw it }
            return entries[key]
        }
        override suspend fun save(forecast: List<ForecastDay>, key: String, fetchedAt: Instant) {
            events += "save"
            onSave()
            saveFailure?.let { throw it }
            entries[key] = CachedForecast(forecast, fetchedAt)
        }
    }
}
