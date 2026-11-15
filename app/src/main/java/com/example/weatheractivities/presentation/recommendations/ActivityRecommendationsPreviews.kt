package com.example.weatheractivities.presentation.recommendations

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme

private val previewCity = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")

@Preview(name = "Loading - light", showBackground = true)
@Preview(name = "Loading - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoadingPreview() = RecommendationsPreview(ActivityRecommendationsStatus.Loading)

@Preview(name = "Results - light", showBackground = true)
@Preview(name = "Results - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ResultsPreview() = RecommendationsPreview(ActivityRecommendationsStatus.Results(listOf(
    ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.OUTDOOR_SIGHTSEEING, 85, "2026-11-15", "Good weather for outdoor sightseeing.")),
    ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.SURFING, 85, "2026-11-15", "Weather-only estimate. Wave conditions are unknown.")),
    ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.INDOOR_SIGHTSEEING, 65, "2026-11-15", "Rain makes indoor activities a good choice.")),
    ActivityRecommendationRowUiModel(ActivityRecommendation(ActivityType.SKIING, 20, "2026-11-15", "Little new snow expected. Check resort conditions.")),
)))

@Preview(name = "Empty - light", showBackground = true)
@Preview(name = "Empty - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyPreview() = RecommendationsPreview(ActivityRecommendationsStatus.Empty)

@Preview(name = "Error - light", showBackground = true)
@Preview(name = "Error - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorPreview() = RecommendationsPreview(ActivityRecommendationsStatus.Error(null))

@Composable
private fun RecommendationsPreview(status: ActivityRecommendationsStatus) {
    WeatherActivitiesTheme {
        ActivityRecommendationsScreen(ActivityRecommendationsUiState(previewCity, status), {}, {}, {}, {})
    }
}
