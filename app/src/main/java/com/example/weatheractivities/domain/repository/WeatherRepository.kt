package com.example.weatheractivities.domain.repository

import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy

interface WeatherRepository {
    suspend fun getForecast(
        latitude: Double,
        longitude: Double,
        timeZoneId: String?,
        policy: ForecastLoadPolicy,
    ): List<ForecastDay>
}
