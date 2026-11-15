package com.example.weatheractivities.presentation.citysearch

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.repository.CityRepository
import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CitySearchScreenTest {
    @get:Rule val compose = createComposeRule()
    private val london = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")
    private val ontario = City(6058560, "London", "Canada", "Ontario", 42.9849, -81.2453, "America/Toronto")

    @Test fun initialScreenShowsTitleInputAndIdleState() {
        render()
        compose.onNodeWithText("Weather Activities").assertIsDisplayed()
        compose.onNodeWithTag(CitySearchTags.INPUT).assertIsDisplayed()
        compose.onNodeWithTag(CitySearchTags.IDLE).assertIsDisplayed()
    }

    @Test fun searchButtonInitiallyDisabled() {
        render()
        compose.onNodeWithTag(CitySearchTags.SEARCH_BUTTON).assertIsNotEnabled()
    }

    @Test fun validInputEnablesSearchWithoutSubmitting() {
        var searches = 0
        render(onSearch = { searches++ })
        compose.onNodeWithTag(CitySearchTags.INPUT).performTextInput(" Lo ")
        compose.onNodeWithTag(CitySearchTags.SEARCH_BUTTON).assertIsEnabled()
        compose.runOnIdle { assertEquals(0, searches) }
    }

    @Test fun invalidInputCannotSubmitWithButtonOrKeyboard() {
        var searches = 0
        render(onSearch = { searches++ })
        compose.onNodeWithTag(CitySearchTags.INPUT).performTextInput(" L ")
        compose.onNodeWithTag(CitySearchTags.SEARCH_BUTTON).assertIsNotEnabled().performTouchInput { click() }
        compose.onNodeWithTag(CitySearchTags.INPUT).performImeAction()
        compose.runOnIdle { assertEquals(0, searches) }
    }

    @Test fun searchButtonInvokesCallbackOnce() {
        var searches = 0
        render(onSearch = { searches++ })
        compose.onNodeWithTag(CitySearchTags.INPUT).performTextInput("London")
        compose.onNodeWithTag(CitySearchTags.SEARCH_BUTTON).performClick()
        compose.runOnIdle { assertEquals(1, searches) }
    }

    @Test fun keyboardSearchInvokesCallbackOnce() {
        var searches = 0
        render(onSearch = { searches++ })
        compose.onNodeWithTag(CitySearchTags.INPUT).performTextInput("London")
        compose.onNodeWithTag(CitySearchTags.INPUT).performImeAction()
        compose.runOnIdle { assertEquals(1, searches) }
    }

    @Test fun loadingIndicatorAppears() {
        render(CitySearchUiState("London", CitySearchStatus.Loading))
        compose.onNodeWithTag(CitySearchTags.LOADING).assertIsDisplayed().assertTextContains("Searching…")
    }

    @Test fun matchingCitiesDisplayNamesAndSubtitles() {
        render(results())
        compose.onNodeWithTag(CitySearchTags.RESULTS_LIST).assertIsDisplayed()
        compose.onNodeWithTag(CitySearchTags.city(london.id)).assertIsDisplayed()
            .assertTextContains("London").assertTextContains("England, United Kingdom")
        compose.onNodeWithTag(CitySearchTags.city(ontario.id)).assertIsDisplayed()
            .assertTextContains("Ontario, Canada")
    }

    @Test fun citySelectionPreservesEveryDomainField() {
        var selected: City? = null
        render(results(), onCitySelected = { selected = it })
        compose.onNodeWithTag(CitySearchTags.city(ontario.id)).performClick()
        compose.runOnIdle { assertEquals(ontario, selected) }
    }

    @Test fun cityWithoutRegionOrCountryStillRendersAndSelects() {
        val city = london.copy(region = null, country = "", timeZoneId = null)
        var selected: City? = null
        render(CitySearchUiState("London", CitySearchStatus.Results(listOf(CityRowUiModel(city)))),
            onCitySelected = { selected = it })
        compose.onNodeWithTag(CitySearchTags.city(city.id)).assertTextContains("London").performClick()
        compose.runOnIdle { assertEquals(city, selected) }
    }

    @Test fun emptyStateAppears() {
        render(CitySearchUiState("UnknownCity", CitySearchStatus.Empty))
        compose.onNodeWithTag(CitySearchTags.EMPTY).assertIsDisplayed().assertTextContains("No Cities Found")
    }

    @Test fun errorStateDisplaysTheFailureMessage() {
        render(CitySearchUiState("London", CitySearchStatus.Error("Network unavailable")))
        compose.onNodeWithTag(CitySearchTags.ERROR).assertIsDisplayed()
            .assertTextContains("Search Failed").assertTextContains("Network unavailable")
    }

    @Test fun errorWithoutMessageUsesLocalizedFallback() {
        render(CitySearchUiState("London", CitySearchStatus.Error(null)))
        compose.onNodeWithTag(CitySearchTags.ERROR)
            .assertTextContains("Unable to search for cities. Please try again.")
    }

    @Test fun darkThemeRendersResults() {
        render(results(), darkTheme = true)
        compose.onNodeWithTag(CitySearchTags.city(london.id)).assertIsDisplayed()
    }

    @Test fun duplicateCityIdsDoNotCrashLazyColumn() {
        render(CitySearchUiState("London", CitySearchStatus.Results(listOf(CityRowUiModel(london), CityRowUiModel(london)))))
        compose.onNodeWithTag(CitySearchTags.RESULTS_LIST).assertIsDisplayed()
    }

    @Test fun routeConnectsKeyboardSearchToViewModelAndSelection() {
        val queries = mutableListOf<String>()
        var selected: City? = null
        val useCase = SearchCitiesUseCase(object : CityRepository {
            override suspend fun searchCities(query: String): List<City> {
                queries += query
                return listOf(london)
            }
        })
        compose.setContent {
            WeatherActivitiesTheme {
                Scaffold { padding ->
                    CitySearchRoute(useCase, { selected = it }, Modifier.padding(padding))
                }
            }
        }
        compose.onNodeWithTag(CitySearchTags.INPUT).performTextInput("  London  ")
        compose.runOnIdle { assertTrue(queries.isEmpty()) }
        compose.onNodeWithTag(CitySearchTags.INPUT).performImeAction()
        compose.onNodeWithTag(CitySearchTags.RESULTS_LIST).assertIsDisplayed()
        compose.onNodeWithTag(CitySearchTags.city(london.id)).performClick()
        compose.runOnIdle {
            assertEquals(listOf("London"), queries)
            assertEquals(london, selected)
        }
    }

    private fun results() = CitySearchUiState("London", CitySearchStatus.Results(listOf(
        CityRowUiModel(london), CityRowUiModel(ontario),
    )))

    private fun render(
        initial: CitySearchUiState = CitySearchUiState(),
        onSearch: () -> Unit = {},
        onCitySelected: (City) -> Unit = {},
        darkTheme: Boolean = false,
    ) {
        compose.setContent {
            var state by remember { mutableStateOf(initial) }
            WeatherActivitiesTheme(darkTheme = darkTheme) {
                Scaffold { padding ->
                    CitySearchScreen(state, { state = state.copy(query = it) }, onSearch, onCitySelected, Modifier.padding(padding))
                }
            }
        }
    }
}
