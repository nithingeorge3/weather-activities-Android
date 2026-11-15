package com.example.weatheractivities.domain.usecase

import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.domain.repository.WeatherRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MAXIMUM_FORECAST_DAYS = 7

class GetActivityRecommendationsUseCase(private val repository: WeatherRepository) {
    suspend fun execute(
        latitude: Double,
        longitude: Double,
        timeZoneId: String?,
        policy: ForecastLoadPolicy,
    ): List<ActivityRecommendation> {
        val forecast = repository.getForecast(latitude, longitude, timeZoneId, policy)
        currentCoroutineContext().ensureActive()

        // Preserve repository order when limiting the forecast, before selecting best days.
        val days = forecast.take(MAXIMUM_FORECAST_DAYS)
        if (days.isEmpty()) return emptyList()

        return ActivityType.entries.map { activity ->
            val best = days.mapNotNull { day ->
                score(activity, day)?.let { ScoredDay(day, it) }
            }.sortedWith(
                compareByDescending<ScoredDay> { it.score }.thenBy { it.day.date },
            ).firstOrNull()

            ActivityRecommendation(
                activity = activity,
                score = best?.score ?: 0,
                bestDay = best?.day?.date ?: "",
                explanation = explanation(activity, best?.day),
            )
        }.sortedWith(
            compareByDescending<ActivityRecommendation> { it.score }
                .thenBy { it.activity.rawValue },
        )
    }

    private data class ScoredDay(val day: ForecastDay, val score: Int)

    private fun score(activity: ActivityType, day: ForecastDay): Int? = when (activity) {
        ActivityType.SKIING -> skiingScore(day)
        ActivityType.SURFING -> surfingScore(day)
        ActivityType.OUTDOOR_SIGHTSEEING -> outdoorSightseeingScore(day)
        ActivityType.INDOOR_SIGHTSEEING -> indoorSightseeingScore(day)
    }

    private fun skiingScore(day: ForecastDay): Int? {
        val snow = day.snowfallSum ?: return null
        val temperature = day.temperatureMax ?: return null
        val wind = day.windSpeedMax ?: return null

        val snowScore = when {
            snow >= 5 -> 65
            snow > 0 -> 35
            else -> 5
        }
        val temperatureScore = when {
            temperature <= 2 -> 20
            temperature <= 6 -> 10
            else -> 0
        }
        val windScore = when {
            wind <= 25 -> 15
            wind <= 40 -> 5
            else -> 0
        }
        val stormPenalty = if (day.isStormy()) 20 else 0
        return (snowScore + temperatureScore + windScore - stormPenalty).coerceIn(0, 100)
    }

    private fun surfingScore(day: ForecastDay): Int? {
        val temperature = day.temperatureMax ?: return null
        val precipitation = day.precipitationSum ?: return null
        val wind = day.windSpeedMax ?: return null

        // Weather only: the source implementation has no wave or coastal data.
        val windScore = when {
            wind in 10.0..30.0 -> 50
            wind < 45 -> 20
            else -> 0
        }
        val temperatureScore = when {
            temperature >= 15 -> 25
            temperature >= 8 -> 10
            else -> 0
        }
        val precipitationScore = if (precipitation < 5) 25 else 0
        val stormPenalty = if (day.isStormy()) 60 else 0
        return (windScore + temperatureScore + precipitationScore - stormPenalty).coerceIn(0, 100)
    }

    private fun outdoorSightseeingScore(day: ForecastDay): Int? {
        val temperature = day.temperatureMax ?: return null
        val precipitation = day.precipitationSum ?: return null
        val wind = day.windSpeedMax ?: return null

        val temperatureScore = when (temperature) {
            in 10.0..25.0 -> 30
            in 5.0..30.0 -> 15
            else -> 0
        }
        val precipitationScore = when {
            precipitation < 1 -> 25
            precipitation < 5 -> 10
            else -> 0
        }
        val windScore = when {
            wind < 20 -> 10
            wind < 40 -> 5
            else -> 0
        }
        val rainProbabilityPenalty = if ((day.precipitationProbabilityMax ?: 0) >= 70) 10 else 0
        val stormPenalty = if (day.isStormy()) 35 else 0
        return (35 + temperatureScore + precipitationScore + windScore -
            rainProbabilityPenalty - stormPenalty).coerceIn(0, 100)
    }

    private fun indoorSightseeingScore(day: ForecastDay): Int? {
        val temperature = day.temperatureMax ?: return null
        val precipitation = day.precipitationSum ?: return null
        val wind = day.windSpeedMax ?: return null

        val precipitationScore = when {
            precipitation >= 10 -> 30
            precipitation >= 3 -> 20
            else -> 5
        }
        val windScore = if (wind >= 35) 15 else 0
        val temperatureScore = if (temperature < 5 || temperature > 30) 15 else 0
        val stormScore = if (day.isStormy()) 15 else 0
        return (45 + precipitationScore + windScore + temperatureScore + stormScore).coerceIn(0, 100)
    }

    private fun ForecastDay.isStormy(): Boolean = weatherCode?.let { it in 95..99 } ?: false

    private fun explanation(activity: ActivityType, day: ForecastDay?): String {
        if (day == null) return "Not enough weather data available."

        return when (activity) {
            ActivityType.SKIING -> if ((day.snowfallSum ?: 0.0) < 1) {
                "Little new snow expected. Check resort conditions."
            } else {
                "Snow is forecast. Check local ski conditions."
            }
            ActivityType.SURFING -> if (day.isStormy()) {
                "Stormy weather expected. Wave conditions are unknown."
            } else {
                "Weather-only estimate. Wave conditions are unknown."
            }
            ActivityType.OUTDOOR_SIGHTSEEING -> when {
                (day.precipitationSum ?: 0.0) >= 5 -> "Rain may affect outdoor activities."
                (day.windSpeedMax ?: 0.0) >= 40 -> "Strong winds may affect outdoor activities."
                day.temperatureMax != null &&
                    (day.temperatureMax < 5 || day.temperatureMax > 30) ->
                    "Temperatures may be uncomfortable outdoors."
                else -> "Good weather for outdoor sightseeing."
            }
            ActivityType.INDOOR_SIGHTSEEING -> when {
                (day.precipitationSum ?: 0.0) >= 3 -> "Rain makes indoor activities a good choice."
                (day.windSpeedMax ?: 0.0) >= 35 -> "Windy weather favours indoor activities."
                else -> "A good alternative to outdoor activities."
            }
        }
    }
}
