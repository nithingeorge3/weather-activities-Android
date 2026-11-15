package com.example.weatheractivities.presentation.recommendations

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecommendationsQualityTest {
    @get:Rule val compose = createComposeRule()
    private val city = City(1, "Newcastle upon Tyne", "United Kingdom", "England", 54.9783, -1.6178, "Europe/London")
    private val row = ActivityRecommendationRowUiModel(ActivityRecommendation(
        ActivityType.OUTDOOR_SIGHTSEEING, 85, "2026-11-15", "Good weather for outdoor sightseeing.",
    ))

    @Test fun longCityTitleFitsToolbarAndKeepsFullAccessibleNameAtLargeText() {
        render()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(city.name).assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        // A constrained toolbar should ellipsize one line, not clip several lines vertically.
        assertEquals(1, layouts.single().lineCount)
        compose.onNodeWithTag(RecommendationsTags.BACK).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag(RecommendationsTags.REFRESH).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test fun darkLargeTextCardExposesTitleScoreExplanationAndDayTogether() {
        render(dark = true)
        compose.onNodeWithTag(RecommendationsTags.row(row.id)).assertIsDisplayed()
            .assertTextContains("Outdoor sightseeing").assertTextContains("85/100")
            .assertTextContains("Good weather for outdoor sightseeing.")
            .assertTextContains("Best day:", substring = true)
        assertTrue(compose.onNodeWithTag(RecommendationsTags.row(row.id)).fetchSemanticsNode().config.isMergingSemanticsOfDescendants)
    }

    private fun render(dark: Boolean = false) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                WeatherActivitiesTheme(darkTheme = dark) {
                    ActivityRecommendationsScreen(
                        ActivityRecommendationsUiState(city, ActivityRecommendationsStatus.Results(listOf(row))),
                        {}, {}, {}, {}, Modifier.requiredSize(width = 360.dp, height = 640.dp),
                    )
                }
            }
        }
    }
}
