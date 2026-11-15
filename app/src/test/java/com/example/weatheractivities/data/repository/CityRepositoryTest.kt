package com.example.weatheractivities.data.repository

import com.example.weatheractivities.data.dto.CityDto
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.londonDto
import com.example.weatheractivities.networking.CityService
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CityRepositoryTest {
    @Test
    fun mapsAllIosCityFixtureFields() = runTest {
        val service = FakeCityService(listOf(londonDto()))
        assertEquals(
            listOf(City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")),
            RemoteCityRepository(service).searchCities("London"),
        )
        assertEquals(listOf("London"), service.queries)
    }

    @Test
    fun mapsMissingCountryToEmptyStringAndPreservesOtherNulls() = runTest {
        val service = FakeCityService(listOf(CityDto(123, "Test City", 50.0, -1.0)))
        assertEquals(
            listOf(City(123, "Test City", "", null, 50.0, -1.0, null)),
            RemoteCityRepository(service).searchCities("Test City"),
        )
    }

    @Test
    fun emptyServiceResultStaysEmpty() = runTest {
        assertEquals(emptyList<City>(), RemoteCityRepository(FakeCityService()).searchCities("Unknown"))
    }

    @Test
    fun preservesResultOrderAndDuplicates() = runTest {
        val service = FakeCityService(listOf(londonDto().copy(id = 2), londonDto(), londonDto()))
        assertEquals(listOf(2, 2643743, 2643743), RemoteCityRepository(service).searchCities("London").map { it.id })
    }

    @Test
    fun forwardsQueryWithoutAddingRepositoryValidation() = runTest {
        val service = FakeCityService()
        RemoteCityRepository(service).searchCities(" L ")
        assertEquals(listOf(" L "), service.queries)
    }

    @Test
    fun networkErrorPropagatesUnchanged() = runTest {
        val error = IOException("offline")
        val repository = RemoteCityRepository(FakeCityService(error = error))
        assertSame(error, expectFailure<IOException> { repository.searchCities("London") })
    }

    @Test
    fun decodingErrorPropagatesUnchanged() = runTest {
        val error = SerializationException("invalid city")
        val repository = RemoteCityRepository(FakeCityService(error = error))
        assertSame(error, expectFailure<SerializationException> { repository.searchCities("London") })
    }

    @Test
    fun cancellationPropagatesUnchanged() = runTest {
        val error = CancellationException("cancelled")
        val repository = RemoteCityRepository(FakeCityService(error = error))
        assertSame(error, expectFailure<CancellationException> { repository.searchCities("London") })
    }

    private class FakeCityService(
        private val cities: List<CityDto> = emptyList(),
        private val error: Exception? = null,
    ) : CityService {
        val queries = mutableListOf<String>()
        override suspend fun searchCities(query: String): List<CityDto> {
            queries += query
            error?.let { throw it }
            return cities
        }
    }
}
