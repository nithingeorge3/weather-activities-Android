package com.example.weatheractivities.di

import com.example.weatheractivities.data.mapper.InconsistentForecastDataException
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.fixture
import com.example.weatheractivities.networking.OpenMeteoServices
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AppContainerTest {
    private lateinit var geocoding: MockWebServer
    private lateinit var forecast: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        geocoding = MockWebServer().apply { start() }
        forecast = MockWebServer().apply { start() }
        client = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build()
        container = AppContainer(OpenMeteoServices(
            client, geocoding.url("/").toString(), forecast.url("/").toString(),
        ))
    }

    @After
    fun tearDown() {
        client.dispatcher.executorService.shutdownNow()
        client.connectionPool.evictAll()
        geocoding.shutdown()
        forecast.shutdown()
    }

    @Test(timeout = 10000)
    fun citySearchUsesGeocodingHostAndMapsIosFixtureEndToEnd() = runBlocking {
        geocoding.enqueue(MockResponse().setBody(fixture("CitySearchSuccess.json")))
        assertEquals(
            listOf(City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")),
            container.searchCities.execute("  London  "),
        )
        assertEquals("London", checkNotNull(geocoding.takeRequest(1, TimeUnit.SECONDS)).requestUrl?.queryParameter("name"))
        assertEquals(0, forecast.requestCount)
    }

    @Test(timeout = 10000)
    fun forecastFlowsThroughRepositoryAndUnchangedPhaseTwoScorer() = runBlocking {
        forecast.enqueue(MockResponse().setBody(fixture("ForecastSuccess.json")))
        val result = container.getActivityRecommendations.execute(51.5, -0.12, "Europe/London", ForecastLoadPolicy.REGULAR)
        assertEquals(
            listOf(ActivityType.OUTDOOR_SIGHTSEEING, ActivityType.SURFING, ActivityType.INDOOR_SIGHTSEEING, ActivityType.SKIING),
            result.map { it.activity },
        )
        assertEquals(listOf(85, 85, 65, 20), result.map { it.score })
        assertEquals(List(4) { "2026-11-15" }, result.map { it.bestDay })
        assertEquals("/v1/forecast", checkNotNull(forecast.takeRequest(1, TimeUnit.SECONDS)).requestUrl?.encodedPath)
        assertEquals(0, geocoding.requestCount)
    }

    @Test(timeout = 10000)
    fun inconsistentIosResponseFailsAfterDecodingInsteadOfScoringMisalignedData() = runBlocking {
        val json = fixture("ForecastSuccess.json").replace(
            Regex("\"wind_speed_10m_max\"\\s*:\\s*\\[[^]]*]"), "\"wind_speed_10m_max\":[]",
        )
        forecast.enqueue(MockResponse().setBody(json))
        expectFailure<InconsistentForecastDataException> {
            container.getActivityRecommendations.execute(51.5, -0.12, null, ForecastLoadPolicy.REFRESH)
        }
        Unit
    }
}
