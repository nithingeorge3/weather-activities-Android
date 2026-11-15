package com.example.weatheractivities.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Array keys are required, but individual weather measurements may be null. */
@Serializable
data class DailyForecastDto(
    val time: List<String>,
    @SerialName("temperature_2m_max") val temperatureMax: List<Double?>,
    @SerialName("temperature_2m_min") val temperatureMin: List<Double?>,
    @SerialName("precipitation_sum") val precipitationSum: List<Double?>,
    @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?>,
    @SerialName("snowfall_sum") val snowfallSum: List<Double?>,
    @SerialName("wind_speed_10m_max") val windSpeedMax: List<Double?>,
    @SerialName("weather_code") val weatherCode: List<Int?>,
)
