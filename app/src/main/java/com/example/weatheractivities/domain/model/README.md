# Domain models

ForecastDay, ActivityRecommendation and City are immutable Kotlin data classes.
ActivityType and ForecastLoadPolicy are enum classes. Weather fields preserve
nulls, and ActivityType stores the iOS raw values used to break ranking ties.
City keeps optional region/timeZoneId and uses an empty country when absent.
Keep API serialization and Android dependencies outside these models.
