package com.example.weatheractivities.di

import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.forecastDto
import com.example.weatheractivities.networking.CityService
import com.example.weatheractivities.networking.ForecastService
import com.example.weatheractivities.persistence.ForecastCacheStore
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CacheInitializationTest {
    @Test fun unavailableRoomDoesNotBlockContainerSearchOrNetworkRecommendations() = runTest {
        var opens = 0
        val store = ForecastCacheStore { opens++; throw IllegalStateException("Room unavailable") }
        val container = AppContainer(cities, forecast, store)
        assertEquals(0, opens)
        assertTrue(container.searchCities.execute("London").isEmpty())
        assertEquals(0, opens)
        val result = container.getActivityRecommendations.execute(51.5, -0.12, null, ForecastLoadPolicy.REGULAR)
        assertEquals(listOf(85, 85, 65, 20), result.map { it.score })
        assertEquals(1, opens)
    }

    @Test fun unavailableRoomPreservesNetworkFailureAndRefreshNeverInitializesIt() = runTest {
        var opens = 0
        val offline = IOException("offline")
        val container = AppContainer(cities, object : ForecastService {
            override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?) = throw offline
        }, ForecastCacheStore { opens++; throw IllegalStateException("Room unavailable") })
        assertSame(offline, expectFailure<IOException> {
            container.getActivityRecommendations.execute(51.5, -0.12, null, ForecastLoadPolicy.REFRESH)
        })
        assertEquals(0, opens)
        assertSame(offline, expectFailure<IOException> {
            container.getActivityRecommendations.execute(51.5, -0.12, null, ForecastLoadPolicy.REGULAR)
        })
        assertEquals(1, opens)
    }

    private val cities = object : CityService {
        override suspend fun searchCities(query: String) = emptyList<com.example.weatheractivities.data.dto.CityDto>()
    }
    private val forecast = object : ForecastService {
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?) = forecastDto()
    }
}
