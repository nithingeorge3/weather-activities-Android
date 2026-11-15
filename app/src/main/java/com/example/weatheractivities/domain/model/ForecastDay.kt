package com.example.weatheractivities.domain.model

/** Daily weather in Celsius, mm of precipitation, cm of snowfall and km/h of wind. */
data class ForecastDay(
    // Keep the API's ISO date string so selection matches the iOS comparison rules.
    val date: String,
    val temperatureMax: Double? = null,
    val temperatureMin: Double? = null,
    val precipitationSum: Double? = null,
    val precipitationProbabilityMax: Int? = null,
    val snowfallSum: Double? = null,
    val windSpeedMax: Double? = null,
    val weatherCode: Int? = null,
)
