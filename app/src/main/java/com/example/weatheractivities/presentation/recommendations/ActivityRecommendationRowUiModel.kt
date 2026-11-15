package com.example.weatheractivities.presentation.recommendations

import androidx.annotation.StringRes
import com.example.weatheractivities.R
import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

data class ActivityRecommendationRowUiModel(val recommendation: ActivityRecommendation) {
    val id: String get() = recommendation.activity.rawValue

    @get:StringRes
    val titleRes: Int get() = when (recommendation.activity) {
        ActivityType.SKIING -> R.string.activity_skiing
        ActivityType.SURFING -> R.string.activity_surfing
        ActivityType.OUTDOOR_SIGHTSEEING -> R.string.activity_outdoor
        ActivityType.INDOOR_SIGHTSEEING -> R.string.activity_indoor
    }

    /** A date-only value must not shift when the device and city use different time zones. */
    fun formattedDay(locale: Locale, pattern: String): String? {
        val raw = recommendation.bestDay
        if (raw.isEmpty()) return null
        return try {
            LocalDate.parse(raw).format(DateTimeFormatter.ofPattern(pattern, locale))
        } catch (_: DateTimeParseException) {
            raw
        }
    }
}
