package com.example.weatheractivities.presentation

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.domain.repository.CityRepository
import com.example.weatheractivities.domain.repository.WeatherRepository
import com.example.weatheractivities.domain.usecase.GetActivityRecommendationsUseCase
import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase
import com.example.weatheractivities.presentation.citysearch.CitySearchStatus
import com.example.weatheractivities.presentation.citysearch.CitySearchViewModel
import com.example.weatheractivities.presentation.recommendations.ActivityRecommendationsStatus
import com.example.weatheractivities.presentation.recommendations.ActivityRecommendationsViewModel
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkFailurePresentationTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val failures = listOf(
        UnknownHostException("Unable to resolve host api.open-meteo.com"),
        ConnectException("Failed to connect to 127.0.0.1:1234"),
        SocketTimeoutException("Read timed out at socket"),
    )

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() {
        store.clear()
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    @Test fun searchTransportFailuresSelectLocalizedFallbackAndKeepQueryRetryable() = runTest {
        var failure: Exception = failures.first()
        val repository = object : CityRepository {
            override suspend fun searchCities(query: String): List<City> = throw failure
        }
        val vm = ViewModelProvider.create(store, CitySearchViewModel.factory(SearchCitiesUseCase(repository)))[CitySearchViewModel::class]
        vm.onQueryChanged("London")
        failures.forEach {
            failure = it
            vm.search()
            runCurrent()
            assertEquals(CitySearchStatus.Error(null), vm.uiState.value.status)
            assertEquals("London", vm.uiState.value.query)
            assertTrue(vm.uiState.value.canSearch)
        }
    }

    @Test fun forecastTransportFailuresSelectLocalizedFallbackWithoutRefreshAlert() = runTest {
        var failure: Exception = failures.first()
        val repository = object : WeatherRepository {
            override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?, policy: ForecastLoadPolicy): List<ForecastDay> = throw failure
        }
        val city = City(1, "London", "United Kingdom", "England", 51.5, -0.12, "Europe/London")
        val vm = ViewModelProvider.create(store,
            ActivityRecommendationsViewModel.factory(city, GetActivityRecommendationsUseCase(repository)))[ActivityRecommendationsViewModel::class]
        failures.forEach {
            failure = it
            vm.load()
            runCurrent()
            assertEquals(ActivityRecommendationsStatus.Error(null), vm.uiState.value.status)
            assertFalse(vm.uiState.value.showRefreshError)
            assertEquals(city, vm.uiState.value.city)
        }
    }
}
