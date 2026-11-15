package com.example.weatheractivities.domain.model

data class ActivityRecommendation(
    val activity: ActivityType,
    val score: Int,
    val bestDay: String,
    val explanation: String,
) {
    val id: ActivityType
        get() = activity
}
