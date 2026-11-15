package com.example.weatheractivities

import com.example.weatheractivities.data.dto.CityDto
import com.example.weatheractivities.data.dto.DailyForecastDto
import com.example.weatheractivities.data.dto.ForecastResponseDto

internal fun fixture(name: String): String = checkNotNull(
    object {}.javaClass.getResourceAsStream("/fixtures/$name"),
) { "Missing test fixture: $name" }.bufferedReader().use { it.readText() }

internal fun londonDto() = CityDto(
    id = 2643743, name = "London", latitude = 51.5085, longitude = -0.1257,
    country = "United Kingdom", admin1 = "England", timezone = "Europe/London",
)

internal fun forecastDto() = ForecastResponseDto(
    DailyForecastDto(
        time = listOf("2026-11-15"),
        temperatureMax = listOf(12.5), temperatureMin = listOf(6.2),
        precipitationSum = listOf(3.0), precipitationProbabilityMax = listOf(60),
        snowfallSum = listOf(0.0), windSpeedMax = listOf(18.0), weatherCode = listOf(61),
    ),
)

internal suspend inline fun <reified T : Throwable> expectFailure(block: () -> Unit): T {
    try {
        block()
    } catch (error: Throwable) {
        if (error is T) return error
        throw AssertionError("Expected ${T::class.java.simpleName}, got $error", error)
    }
    throw AssertionError("Expected ${T::class.java.simpleName}, but the call succeeded")
}
