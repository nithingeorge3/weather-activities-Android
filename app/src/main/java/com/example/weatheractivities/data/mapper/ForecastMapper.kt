package com.example.weatheractivities.data.mapper

import com.example.weatheractivities.data.dto.ForecastResponseDto
import com.example.weatheractivities.domain.model.ForecastDay

class InconsistentForecastDataException : IllegalStateException("Weather forecast data is incomplete.")

fun ForecastResponseDto.toDomain(): List<ForecastDay> {
    val count = daily.time.size
    val fieldCounts = listOf(
        daily.temperatureMax.size,
        daily.temperatureMin.size,
        daily.precipitationSum.size,
        daily.precipitationProbabilityMax.size,
        daily.snowfallSum.size,
        daily.windSpeedMax.size,
        daily.weatherCode.size,
    )
    if (fieldCounts.any { it != count }) throw InconsistentForecastDataException()

    return daily.time.indices.map { index ->
        ForecastDay(
            date = daily.time[index],
            temperatureMax = daily.temperatureMax[index],
            temperatureMin = daily.temperatureMin[index],
            precipitationSum = daily.precipitationSum[index],
            precipitationProbabilityMax = daily.precipitationProbabilityMax[index],
            snowfallSum = daily.snowfallSum[index],
            windSpeedMax = daily.windSpeedMax[index],
            weatherCode = daily.weatherCode[index],
        )
    }
}
