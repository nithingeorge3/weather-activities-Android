package com.example.weatheractivities.persistence

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_forecasts")
data class CachedForecastEntity(
    @PrimaryKey val cacheKey: String,
    val payload: String,
    val fetchedAtEpochMillis: Long,
)
