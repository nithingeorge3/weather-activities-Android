package com.example.weatheractivities.presentation.recommendations

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.weatheractivities.data.dto.*
import com.example.weatheractivities.di.AppContainer
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.networking.CityService
import com.example.weatheractivities.networking.ForecastService
import com.example.weatheractivities.presentation.WeatherActivitiesApp
import com.example.weatheractivities.presentation.citysearch.CitySearchTags
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecommendationsNavigationTest {
    @get:Rule val compose = createComposeRule()
    private val cities = listOf(
        CityDto(2643743, "London", 51.5085, -0.1257, "United Kingdom", "England", "Europe/London"),
        CityDto(6058560, "London", 42.9849, -81.2453, "Canada", "Ontario", "America/Toronto"),
    )

    @Test fun fullFlowPreservesSearchAndUsesEachSelectedCityCoordinatesAndTimezone() {
        val services = FakeServices()
        var selected: City? = null
        showApp(services) { selected = it }
        searchAndSelect(cities[0].id)
        compose.onNodeWithTag(RecommendationsTags.row("outdoorSightseeing")).assertTextContains("85/100")
        compose.onNodeWithTag(RecommendationsTags.LIST).performTouchInput {
            swipeDown(startY = height * 0.15f, endY = height * 0.85f, durationMillis = 500)
        }
        compose.runOnIdle {
            assertEquals(listOf(Request(51.5085, -0.1257, "Europe/London"), Request(51.5085, -0.1257, "Europe/London")), services.forecasts)
            assertEquals(City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London"), selected)
        }
        compose.onNodeWithTag(RecommendationsTags.BACK).performClick()
        assertSearchPreserved()
        compose.onNodeWithTag(CitySearchTags.city(cities[1].id)).performClick()
        compose.onNodeWithTag(RecommendationsTags.LIST).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(Request(42.9849, -81.2453, "America/Toronto"), services.forecasts.last())
            assertEquals(listOf("London"), services.searches)
        }
        Espresso.pressBack()
        assertSearchPreserved()
    }

    @Test fun refreshFailureRetainsResultsAndRecoveryWorksThroughRealUseCase() {
        val services = FakeServices()
        showApp(services)
        searchAndSelect(cities[0].id)
        compose.runOnIdle { services.failForecast = true }
        compose.onNodeWithTag(RecommendationsTags.REFRESH).performClick()
        compose.onNodeWithTag(RecommendationsTags.REFRESH_ERROR).assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.DISMISS_ERROR).performClick()
        compose.onNodeWithTag(RecommendationsTags.row("outdoorSightseeing")).assertTextContains("85/100")
        compose.runOnIdle { services.failForecast = false }
        compose.onNodeWithTag(RecommendationsTags.REFRESH).performClick()
        compose.onNodeWithTag(RecommendationsTags.REFRESH_ERROR).assertDoesNotExist()
        compose.onNodeWithTag(RecommendationsTags.LIST).assertIsDisplayed()
        compose.runOnIdle { assertEquals(3, services.forecasts.size) }
    }

    @Test fun backDuringLoadCancelsDestinationWorkAndKeepsSearchResults() {
        val services = FakeServices().apply { waitForCancellation = true }
        showApp(services)
        searchAndSelect(cities[0].id, expectResults = false)
        compose.onNodeWithTag(RecommendationsTags.LOADING).assertIsDisplayed()
        Espresso.pressBack()
        compose.waitUntil(timeoutMillis = 5000) { services.cancelled.get() }
        assertSearchPreserved()
        compose.runOnIdle { assertEquals(listOf("London"), services.searches) }
    }

    @Test fun savedBackStackRestoresCityAndSearchWithoutRefetching() {
        val services = FakeServices()
        val container = AppContainer(services, services)
        val restoration = StateRestorationTester(compose)
        restoration.setContent { WeatherActivitiesTheme { WeatherActivitiesApp(container) } }
        searchAndSelect(cities[0].id)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(RecommendationsTags.LIST).assertIsDisplayed()
        compose.onNodeWithText("London").assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.BACK).performClick()
        assertSearchPreserved()
        compose.runOnIdle {
            assertEquals(1, services.forecasts.size)
            assertEquals(1, services.searches.size)
        }
    }

    private fun showApp(services: FakeServices, onSelected: (City) -> Unit = {}) {
        val container = AppContainer(services, services)
        compose.setContent { WeatherActivitiesTheme { WeatherActivitiesApp(container, onCitySelected = onSelected) } }
    }

    private fun searchAndSelect(id: Int, expectResults: Boolean = true) {
        compose.onNodeWithTag(CitySearchTags.INPUT).performTextInput("  London  ")
        compose.onNodeWithTag(CitySearchTags.SEARCH_BUTTON).performClick()
        compose.onNodeWithTag(CitySearchTags.city(id)).performClick()
        if (expectResults) compose.onNodeWithTag(RecommendationsTags.LIST).assertIsDisplayed()
    }

    private fun assertSearchPreserved() {
        compose.onNodeWithTag(CitySearchTags.INPUT).assertTextContains("  London  ")
        compose.onNodeWithTag(CitySearchTags.RESULTS_LIST).assertIsDisplayed()
        compose.onNodeWithTag(CitySearchTags.city(cities[0].id)).assertIsDisplayed()
        compose.onNodeWithTag(CitySearchTags.city(cities[1].id)).assertIsDisplayed()
    }

    private data class Request(val latitude: Double, val longitude: Double, val timeZoneId: String?)
    private inner class FakeServices : CityService, ForecastService {
        val searches = mutableListOf<String>()
        val forecasts = mutableListOf<Request>()
        var failForecast = false
        var waitForCancellation = false
        val cancelled = AtomicBoolean(false)
        override suspend fun searchCities(query: String): List<CityDto> { searches += query; return cities }
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?): ForecastResponseDto {
            forecasts += Request(latitude, longitude, timeZoneId)
            if (waitForCancellation) {
                try { awaitCancellation() } finally { cancelled.set(true) }
            }
            if (failForecast) throw IOException("Offline")
            return ForecastResponseDto(DailyForecastDto(
                listOf("2026-11-15"), listOf(12.5), listOf(6.2), listOf(3.0), listOf(60), listOf(0.0), listOf(18.0), listOf(61),
            ))
        }
    }
}
