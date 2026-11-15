package com.example.weatheractivities.persistence

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [CachedForecastEntity::class], version = 1, exportSchema = true)
abstract class ForecastDatabase : RoomDatabase() {
    abstract fun cachedForecastDao(): CachedForecastDao

    companion object {
        fun create(context: Context): ForecastDatabase = Room.databaseBuilder(
            context.applicationContext,
            ForecastDatabase::class.java,
            "forecast-cache.db",
        ).build()
    }
}
