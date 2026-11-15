package com.example.weatheractivities.presentation.recommendations

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityRecommendationsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val city = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")
    private val rows = listOf(
        ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.OUTDOOR_SIGHTSEEING, 85, "2026-11-15", "Good weather for outdoor sightseeing.")),
        ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.SURFING, 85, "2026-11-15", "Weather-only estimate. Wave conditions are unknown.")),
        ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.INDOOR_SIGHTSEEING, 65, "2026-11-15", "Rain makes indoor activities a good choice.")),
        ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.SKIING, 20, "2026-11-15", "Little new snow expected. Check resort conditions.")),
    )

    @Test fun initialStateShowsCityTitleAndLoading() {
        render(ActivityRecommendationsStatus.Idle)
        compose.onNodeWithText("London").assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.LOADING).assertIsDisplayed()
    }

    @Test fun loadingStateShowsIndicatorAndBackButton() {
        render(ActivityRecommendationsStatus.Loading)
        compose.onNodeWithTag(RecommendationsTags.LOADING).assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.BACK).assertIsEnabled()
    }

    @Test fun allFourRowsDisplayScoresExplanationsAndRecommendedDays() {
        render(ActivityRecommendationsStatus.Results(rows))
        val titles = listOf("Outdoor sightseeing", "Surfing", "Indoor sightseeing", "Skiing")
        val scores = listOf("85/100", "85/100", "65/100", "20/100")
        rows.forEachIndexed { index, row ->
            compose.onNodeWithTag(RecommendationsTags.LIST).performScrollToNode(hasTestTag(RecommendationsTags.row(row.id)))
            compose.onNodeWithTag(RecommendationsTags.row(row.id)).assertIsDisplayed()
                .assertTextContains(titles[index]).assertTextContains(scores[index])
                .assertTextContains(row.recommendation.explanation).assertTextContains("Best day:", substring = true)
        }
    }

    @Test fun missingBestDayDisplaysNotAvailable() {
        val row = rows.first().copy(recommendation = rows.first().recommendation.copy(bestDay = ""))
        render(ActivityRecommendationsStatus.Results(listOf(row)))
        compose.onNodeWithTag(RecommendationsTags.row(row.id)).assertTextContains("Best day: Not available")
    }

    @Test fun emptyStateOffersRetry() {
        var retries = 0
        render(ActivityRecommendationsStatus.Empty, onRetry = { retries++ })
        compose.onNodeWithTag(RecommendationsTags.EMPTY).assertIsDisplayed()
        compose.onNodeWithText("No Recommendations").assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.RETRY).performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test fun errorDisplaysMessageAndRetry() {
        var retries = 0
        render(ActivityRecommendationsStatus.Error("Offline"), onRetry = { retries++ })
        compose.onNodeWithTag(RecommendationsTags.ERROR).assertIsDisplayed()
        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.RETRY).performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test fun missingErrorMessageUsesFallback() {
        render(ActivityRecommendationsStatus.Error(null))
        compose.onNodeWithText("Unable to load recommendations. Please try again.").assertIsDisplayed()
    }

    @Test fun backForwardsCallback() {
        var backs = 0
        render(ActivityRecommendationsStatus.Results(rows), onBack = { backs++ })
        compose.onNodeWithTag(RecommendationsTags.BACK).performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test fun refreshButtonProvidesAccessibleAlternativeToGesture() {
        var refreshes = 0
        render(ActivityRecommendationsStatus.Results(rows), onRefresh = { refreshes++ })
        compose.onNodeWithTag(RecommendationsTags.REFRESH).performClick()
        compose.runOnIdle { assertEquals(1, refreshes) }
    }

    @Test fun pullingListDownTriggersRefresh() {
        var refreshes = 0
        render(ActivityRecommendationsStatus.Results(rows), onRefresh = { refreshes++ })
        compose.onNodeWithTag(RecommendationsTags.LIST).performTouchInput {
            swipeDown(startY = height * 0.15f, endY = height * 0.85f, durationMillis = 500)
        }
        compose.runOnIdle { assertEquals(1, refreshes) }
    }

    @Test fun refreshingKeepsRowsVisibleAndDisablesRefreshButton() {
        render(ActivityRecommendationsStatus.Results(rows), isRefreshing = true)
        compose.onNodeWithTag(RecommendationsTags.LIST).assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.row("outdoorSightseeing")).assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.REFRESH).assertIsNotEnabled()
        compose.onNodeWithTag(RecommendationsTags.REFRESHING).assertIsDisplayed()
    }

    @Test fun refreshFailureDialogCanBeDismissedWithoutRemovingRows() {
        compose.setContent {
            var state by remember { mutableStateOf(ActivityRecommendationsUiState(city, ActivityRecommendationsStatus.Results(rows), showRefreshError = true)) }
            WeatherActivitiesTheme {
                ActivityRecommendationsScreen(state, {}, {}, {}, { state = state.copy(showRefreshError = false) })
            }
        }
        compose.onNodeWithTag(RecommendationsTags.REFRESH_ERROR).assertIsDisplayed()
        compose.onNodeWithText("Showing previous recommendations. Please try again.").assertIsDisplayed()
        compose.onNodeWithTag(RecommendationsTags.DISMISS_ERROR).performClick()
        compose.onNodeWithTag(RecommendationsTags.REFRESH_ERROR).assertDoesNotExist()
        compose.onNodeWithTag(RecommendationsTags.row("outdoorSightseeing")).assertTextContains("85/100")
    }

    @Test fun darkThemeRendersRecommendations() {
        render(ActivityRecommendationsStatus.Results(rows), darkTheme = true)
        compose.onNodeWithTag(RecommendationsTags.row("outdoorSightseeing")).assertIsDisplayed()
    }

    private fun render(
        status: ActivityRecommendationsStatus,
        onBack: () -> Unit = {},
        onRetry: () -> Unit = {},
        onRefresh: () -> Unit = {},
        isRefreshing: Boolean = false,
        darkTheme: Boolean = false,
    ) {
        compose.setContent {
            WeatherActivitiesTheme(darkTheme) {
                ActivityRecommendationsScreen(ActivityRecommendationsUiState(city, status, isRefreshing), onBack, onRetry, onRefresh, {})
            }
        }
    }
}
