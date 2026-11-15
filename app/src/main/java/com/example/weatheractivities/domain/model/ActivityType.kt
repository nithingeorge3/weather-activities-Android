package com.example.weatheractivities.domain.model

/** Stable identifiers also define the iOS tie-breaking order, independently of enum names. */
enum class ActivityType(val rawValue: String) {
    SKIING("skiing"),
    SURFING("surfing"),
    OUTDOOR_SIGHTSEEING("outdoorSightseeing"),
    INDOOR_SIGHTSEEING("indoorSightseeing"),
}
