package com.example.weatheractivities.persistence

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface CachedForecastDao {
    @Query("SELECT * FROM cached_forecasts WHERE cacheKey = :key LIMIT 1")
    suspend fun load(key: String): CachedForecastEntity?

    @Upsert
    suspend fun save(entity: CachedForecastEntity)
}
