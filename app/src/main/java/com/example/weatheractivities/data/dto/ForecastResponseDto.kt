package com.example.weatheractivities.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class ForecastResponseDto(val daily: DailyForecastDto)
