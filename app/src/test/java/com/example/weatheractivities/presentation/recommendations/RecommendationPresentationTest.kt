package com.example.weatheractivities.presentation.recommendations

import com.example.weatheractivities.R
import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.City
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RecommendationPresentationTest {
    @Test fun titlesAndStableIdsCoverAllActivities() {
        val expected = listOf(
            ActivityType.SKIING to R.string.activity_skiing,
            ActivityType.SURFING to R.string.activity_surfing,
            ActivityType.OUTDOOR_SIGHTSEEING to R.string.activity_outdoor,
            ActivityType.INDOOR_SIGHTSEEING to R.string.activity_indoor,
        )
        expected.forEach { (type, title) ->
            val row = ActivityRecommendationRowUiModel(ActivityRecommendation(type, 85, "2026-11-15", "Explanation"))
            assertEquals(title, row.titleRes)
            assertEquals(type.rawValue, row.id)
            assertEquals(85, row.recommendation.score)
            assertEquals("Explanation", row.recommendation.explanation)
        }
    }

    @Test fun formatsRecommendedDayForDisplay() {
        assertEquals("Sun 15 Nov", row("2026-11-15").formattedDay(Locale.UK, "EEE d MMM"))
    }

    @Test fun absentDateUsesLocalizedUnavailablePlaceholderInScreen() {
        assertNull(row("").formattedDay(Locale.UK, "EEE d MMM"))
    }

    @Test fun malformedDatesAreShownUnchanged() {
        for (raw in listOf("unknown", "2026-02-30", "15/11/2026")) {
            assertEquals(raw, row(raw).formattedDay(Locale.UK, "EEE d MMM"))
        }
    }

    @Test fun dateOnlyFormattingDoesNotShiftAcrossTimezones() {
        val original = TimeZone.getDefault()
        try {
            for (zone in listOf("Pacific/Kiritimati", "America/Los_Angeles")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                assertEquals("Sun 15 Nov", row("2026-11-15").formattedDay(Locale.UK, "EEE d MMM"))
            }
        } finally { TimeZone.setDefault(original) }
    }

    @Test fun navigationRoundTripPreservesAllCityFieldsAndSpecialCharacters() {
        val city = City(1, "São Paulo / ? & London", "United Kingdom", "England", 51.508512345, -0.125712345, "Europe/London")
        val encoded = Json.encodeToString(RecommendationsDestination.from(city))
        assertEquals(city, Json.decodeFromString<RecommendationsDestination>(encoded).toCity())
    }

    @Test fun navigationRoundTripPreservesNullRegionAndTimezone() {
        val city = City(2, "Town", "", null, -33.0, 151.0, null)
        val encoded = Json.encodeToString(RecommendationsDestination.from(city))
        assertEquals(city, Json.decodeFromString<RecommendationsDestination>(encoded).toCity())
    }

    private fun row(date: String) = ActivityRecommendationRowUiModel(
        ActivityRecommendation(ActivityType.SKIING, 85, date, "Snow is forecast."),
    )
}
