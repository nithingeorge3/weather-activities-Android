package com.example.weatheractivities.presentation.recommendations

import com.example.weatheractivities.domain.model.City

data class ActivityRecommendationsUiState(
    val city: City,
    val status: ActivityRecommendationsStatus = ActivityRecommendationsStatus.Idle,
    val isRefreshing: Boolean = false,
    val showRefreshError: Boolean = false,
)

sealed interface ActivityRecommendationsStatus {
    data object Idle : ActivityRecommendationsStatus
    data object Loading : ActivityRecommendationsStatus
    data class Results(val rows: List<ActivityRecommendationRowUiModel>) : ActivityRecommendationsStatus
    data object Empty : ActivityRecommendationsStatus
    data class Error(val message: String?) : ActivityRecommendationsStatus
}
