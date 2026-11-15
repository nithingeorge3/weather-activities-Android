package com.example.weatheractivities.presentation.recommendations

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.weatheractivities.di.AppContainer
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.fixture
import com.example.weatheractivities.networking.OpenMeteoServices
import com.example.weatheractivities.presentation.citysearch.CitySearchStatus
import com.example.weatheractivities.presentation.citysearch.CitySearchViewModel
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Real HTTP/converter/repositories/use cases, with a local server and bounded wall-clock waits. */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkFlowIntegrationTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var container: AppContainer

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        server = MockWebServer().apply { start(InetAddress.getByName("127.0.0.1"), 0) }
        client = OkHttpClient.Builder().retryOnConnectionFailure(false).callTimeout(3, TimeUnit.SECONDS).build()
        // After an intentional disconnect, localhost's second (IPv6) route may not have a listener.
        val baseUrl = server.url("/").newBuilder().host("127.0.0.1").build().toString()
        val services = OpenMeteoServices(client, baseUrl, baseUrl)
        container = AppContainer(services.cityService, services.forecastService)
    }

    @After fun tearDown() {
        store.clear()
        dispatcher.scheduler.runCurrent()
        client.dispatcher.executorService.shutdownNow()
        client.connectionPool.evictAll()
        server.shutdown()
        Dispatchers.resetMain()
    }

    @Test fun disconnectedSearchShowsErrorAndSuccessfulRetryKeepsTypedQuery() = runTest {
        val vm = ViewModelProvider.create(store, CitySearchViewModel.factory(container.searchCities))[CitySearchViewModel::class]
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        vm.onQueryChanged("  London  ")
        vm.search()
        awaitNetwork { vm.uiState.first { it.status is CitySearchStatus.Error } }
        assertEquals("  London  ", vm.uiState.value.query)
        assertTrue(vm.uiState.value.canSearch)

        respond("CitySearchSuccess.json")
        vm.search()
        val result = awaitNetwork { vm.uiState.first { it.status !is CitySearchStatus.Loading } }
        assertTrue(result.status.toString(), result.status is CitySearchStatus.Results)
        val city = (result.status as CitySearchStatus.Results).cities.single().city
        assertEquals("London", city.name)
        assertEquals("Europe/London", city.timeZoneId)
        assertEquals("  London  ", result.query)
    }

    @Test fun initialForecastFailureRetriesAndFailedRefreshRetainsRealDecodedScores() = runTest {
        val city = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")
        val vm = ViewModelProvider.create(store,
            ActivityRecommendationsViewModel.factory(city, container.getActivityRecommendations))[ActivityRecommendationsViewModel::class]
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        vm.load()
        awaitNetwork { vm.uiState.first { it.status is ActivityRecommendationsStatus.Error } }

        respond("ForecastSuccess.json")
        vm.load()
        val loaded = awaitNetwork { vm.uiState.first { it.status !is ActivityRecommendationsStatus.Loading } }
        assertTrue(loaded.status.toString(), loaded.status is ActivityRecommendationsStatus.Results)
        val original = loaded.status as ActivityRecommendationsStatus.Results
        assertEquals(listOf(85, 85, 65, 20), original.rows.map { it.recommendation.score })

        server.enqueue(MockResponse().setResponseCode(503).setBody("Temporarily unavailable"))
        vm.refresh()
        val failed = awaitNetwork { vm.uiState.first { it.showRefreshError } }
        assertSame(original, failed.status)
        assertFalse(failed.isRefreshing)

        vm.dismissRefreshError()
        respond("ForecastSuccess.json")
        vm.refresh()
        val recovered = awaitNetwork { vm.uiState.first { !it.isRefreshing } }
        assertFalse(recovered.showRefreshError)
        assertEquals(original, recovered.status)
    }

    private fun respond(name: String) {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture(name)))
    }

    // HTTP uses real threads; an IO-context timeout avoids advancing a virtual deadline before it can reply.
    private suspend fun <T> awaitNetwork(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { withTimeout(5_000) { block() } }
}
