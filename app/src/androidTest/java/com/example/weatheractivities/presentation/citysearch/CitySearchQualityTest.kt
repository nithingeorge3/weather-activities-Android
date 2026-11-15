package com.example.weatheractivities.presentation.citysearch

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CitySearchQualityTest {
    @get:Rule val compose = createComposeRule()
    private val london = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")

    @Test fun shortScreenAtLargeTextCanRevealAndSelectWholeCityRow() {
        var selected: City? = null
        render(CitySearchStatus.Results(listOf(CityRowUiModel(london))), onSelected = { selected = it })
        compose.onNodeWithTag(CitySearchTags.RESULTS_LIST)
            .performTouchInput { swipeUp() }
        compose.onNodeWithTag(CitySearchTags.city(london.id)).assertIsDisplayed()
            .assertHeightIsAtLeast(100.dp).assertTextContains("England, United Kingdom").performClick()
        compose.runOnIdle { assertEquals(london, selected) }
    }

    @Test fun shortScreenAtLargeTextCanScrollToSearchButton() {
        var searches = 0
        render(CitySearchStatus.Idle, onSearch = { searches++ })
        compose.onNodeWithTag(CitySearchTags.SEARCH_BUTTON).performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, searches) }
    }

    @Test fun shortScreenAtLargeTextCanReadFailureAndReturnToInput() {
        render(CitySearchStatus.Error("Network unavailable"))
        compose.onNodeWithTag(CitySearchTags.SCREEN).performTouchInput { swipeUp() }
        compose.onNodeWithTag(CitySearchTags.ERROR).assertIsDisplayed()
            .assertTextContains("Search Failed").assertTextContains("Network unavailable")
        compose.onNodeWithTag(CitySearchTags.SCREEN).performTouchInput { swipeDown() }
        compose.onNodeWithTag(CitySearchTags.INPUT).assertIsDisplayed()
    }

    @Test fun cityRemainsOneLabelledAccessibleButtonWithAnAdequateTouchTarget() {
        render(CitySearchStatus.Results(listOf(CityRowUiModel(london))))
        compose.onNodeWithTag(CitySearchTags.RESULTS_LIST)
            .performTouchInput { swipeUp() }
        compose.onNodeWithTag(CitySearchTags.city(london.id))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction().assertTextContains("London").assertTextContains("England, United Kingdom")
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }

    private fun render(
        status: CitySearchStatus,
        onSearch: () -> Unit = {},
        onSelected: (City) -> Unit = {},
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                WeatherActivitiesTheme {
                    CitySearchScreen(CitySearchUiState("London", status), {}, onSearch, onSelected,
                        Modifier.requiredSize(width = 360.dp, height = 320.dp))
                }
            }
        }
    }
}
