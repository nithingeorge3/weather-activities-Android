package com.example.weatheractivities.data.repository

import com.example.weatheractivities.data.dto.DailyForecastDto
import com.example.weatheractivities.data.dto.ForecastResponseDto
import com.example.weatheractivities.data.mapper.InconsistentForecastDataException
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.forecastDto
import com.example.weatheractivities.networking.ForecastService
import com.example.weatheractivities.networking.InvalidResponseException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class WeatherRepositoryTest {
    @Test
    fun mapsEveryIosForecastFixtureField() = runTest {
        val service = FakeForecastService()
        assertEquals(
            listOf(ForecastDay("2026-11-15", 12.5, 6.2, 3.0, 60, 0.0, 18.0, 61)),
            fetch(RemoteWeatherRepository(service)),
        )
        assertEquals(listOf(Request(51.5, -0.12, "Europe/London")), service.requests)
    }

    @Test
    fun preservesNullWeatherValuesWithoutInventingZeroes() = runTest {
        val response = ForecastResponseDto(DailyForecastDto(
            listOf("2026-11-15"), listOf(null), listOf(null), listOf(null),
            listOf(null), listOf(null), listOf(null), listOf(null),
        ))
        assertEquals(
            listOf(ForecastDay("2026-11-15")),
            fetch(RemoteWeatherRepository(FakeForecastService(response))),
        )
    }

    @Test
    fun preservesDayOrderAndArrayIndexAlignment() = runTest {
        val response = ForecastResponseDto(DailyForecastDto(
            time = listOf("2026-11-16", "2026-11-15"),
            temperatureMax = listOf(12.5, null), temperatureMin = listOf(null, 2.0),
            precipitationSum = listOf(3.0, 7.0), precipitationProbabilityMax = listOf(60, null),
            snowfallSum = listOf(null, 2.5), windSpeedMax = listOf(18.0, 40.0),
            weatherCode = listOf(61, 95),
        ))
        assertEquals(
            listOf(
                ForecastDay("2026-11-16", 12.5, null, 3.0, 60, null, 18.0, 61),
                ForecastDay("2026-11-15", null, 2.0, 7.0, null, 2.5, 40.0, 95),
            ),
            fetch(RemoteWeatherRepository(FakeForecastService(response))),
        )
    }

    @Test
    fun rejectsEachShortWeatherArray() = runTest {
        val daily = forecastDto().daily
        val invalid = listOf(
            daily.copy(temperatureMax = emptyList()),
            daily.copy(temperatureMin = emptyList()),
            daily.copy(precipitationSum = emptyList()),
            daily.copy(precipitationProbabilityMax = emptyList()),
            daily.copy(snowfallSum = emptyList()),
            daily.copy(windSpeedMax = emptyList()),
            daily.copy(weatherCode = emptyList()),
        )
        for (item in invalid) {
            val repository = RemoteWeatherRepository(FakeForecastService(ForecastResponseDto(item)))
            val error = expectFailure<InconsistentForecastDataException> { fetch(repository) }
            assertEquals("Weather forecast data is incomplete.", error.message)
        }
    }

    @Test
    fun rejectsEachLongWeatherArray() = runTest {
        val daily = forecastDto().daily
        val invalid = listOf(
            daily.copy(temperatureMax = listOf(12.5, null)),
            daily.copy(temperatureMin = listOf(6.2, null)),
            daily.copy(precipitationSum = listOf(3.0, null)),
            daily.copy(precipitationProbabilityMax = listOf(60, null)),
            daily.copy(snowfallSum = listOf(0.0, null)),
            daily.copy(windSpeedMax = listOf(18.0, null)),
            daily.copy(weatherCode = listOf(61, null)),
        )
        for (item in invalid) {
            val repository = RemoteWeatherRepository(FakeForecastService(ForecastResponseDto(item)))
            expectFailure<InconsistentForecastDataException> { fetch(repository) }
        }
    }

    @Test
    fun emptyDatesWithNonemptyWeatherIsInconsistent() = runTest {
        val response = forecastDto().copy(daily = forecastDto().daily.copy(time = emptyList()))
        expectFailure<InconsistentForecastDataException> {
            fetch(RemoteWeatherRepository(FakeForecastService(response)))
        }
    }

    @Test
    fun allEmptyArraysReturnAnEmptyForecast() = runTest {
        val response = ForecastResponseDto(DailyForecastDto(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(),
        ))
        assertEquals(emptyList<ForecastDay>(), fetch(RemoteWeatherRepository(FakeForecastService(response))))
    }

    @Test
    fun repositoryDoesNotApplyTheUseCasesSevenDayLimit() = runTest {
        val response = ForecastResponseDto(DailyForecastDto(
            List(8) { "2026-11-${22 - it}" }, List(8) { 12.5 }, List(8) { 6.2 },
            List(8) { 3.0 }, List(8) { 60 }, List(8) { 0.0 }, List(8) { 18.0 }, List(8) { 61 },
        ))
        assertEquals(
            listOf("2026-11-22", "2026-11-21", "2026-11-20", "2026-11-19", "2026-11-18", "2026-11-17", "2026-11-16", "2026-11-15"),
            fetch(RemoteWeatherRepository(FakeForecastService(response))).map { it.date },
        )
    }

    @Test
    fun forwardsNullTimezoneToTheServiceForFallback() = runTest {
        val service = FakeForecastService()
        RemoteWeatherRepository(service).getForecast(0.0, 180.0, null, ForecastLoadPolicy.REGULAR)
        assertEquals(listOf(Request(0.0, 180.0, null)), service.requests)
    }

    @Test
    fun bothPoliciesFetchFreshRemoteDataEveryTime() = runTest {
        val service = FakeForecastService()
        val repository = RemoteWeatherRepository(service)
        assertEquals(12.5, fetch(repository).single().temperatureMax)
        service.response = forecastDto().copy(daily = forecastDto().daily.copy(temperatureMax = listOf(22.5)))
        assertEquals(22.5, fetch(repository, ForecastLoadPolicy.REFRESH).single().temperatureMax)
        service.response = forecastDto().copy(daily = forecastDto().daily.copy(temperatureMax = listOf(32.5)))
        assertEquals(32.5, fetch(repository).single().temperatureMax)
        assertEquals(3, service.requests.size)
    }

    @Test
    fun neitherPolicyFallsBackToPreviouslyReturnedDataOnFailure() = runTest {
        val service = FakeForecastService()
        val repository = RemoteWeatherRepository(service)
        fetch(repository)
        val failure = IOException("offline")
        service.failure = failure
        for (policy in ForecastLoadPolicy.entries) {
            assertSame(failure, expectFailure<IOException> { fetch(repository, policy) })
        }
        assertEquals(3, service.requests.size)
    }

    @Test
    fun decodingFailurePropagatesUnchanged() = runTest {
        val error = SerializationException("invalid daily values")
        val repository = RemoteWeatherRepository(FakeForecastService(failure = error))
        assertSame(error, expectFailure<SerializationException> { fetch(repository) })
    }

    @Test
    fun httpFailurePropagatesUnchanged() = runTest {
        val error = HttpException(Response.error<ForecastResponseDto>(503, "unavailable".toResponseBody()))
        val repository = RemoteWeatherRepository(FakeForecastService(failure = error))
        assertSame(error, expectFailure<HttpException> { fetch(repository) })
    }

    @Test
    fun invalidResponsePropagatesUnchanged() = runTest {
        val error = InvalidResponseException()
        val repository = RemoteWeatherRepository(FakeForecastService(failure = error))
        assertSame(error, expectFailure<InvalidResponseException> { fetch(repository) })
    }

    @Test
    fun cancellationPropagatesUnchanged() = runTest {
        val error = CancellationException("cancelled")
        val repository = RemoteWeatherRepository(FakeForecastService(failure = error))
        assertSame(error, expectFailure<CancellationException> { fetch(repository) })
    }

    @Test
    fun checksCancellationBeforeMappingReturnedData() = runTest {
        // Deliberately inconsistent: cancellation must win over the mapping error.
        val invalid = forecastDto().copy(daily = forecastDto().daily.copy(windSpeedMax = emptyList()))
        val service = FakeForecastService(invalid, onFetch = { currentCoroutineContext().cancel() })
        var returned = false
        val job = launch {
            fetch(RemoteWeatherRepository(service))
            returned = true
        }
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(returned)
    }

    private suspend fun fetch(
        repository: RemoteWeatherRepository,
        policy: ForecastLoadPolicy = ForecastLoadPolicy.REGULAR,
    ) = repository.getForecast(51.5, -0.12, "Europe/London", policy)

    private data class Request(val latitude: Double, val longitude: Double, val timeZoneId: String?)

    private class FakeForecastService(
        var response: ForecastResponseDto = forecastDto(),
        var failure: Exception? = null,
        private val onFetch: suspend () -> Unit = {},
    ) : ForecastService {
        val requests = mutableListOf<Request>()
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?): ForecastResponseDto {
            requests += Request(latitude, longitude, timeZoneId)
            failure?.let { throw it }
            onFetch()
            return response
        }
    }
}
