package com.example.weatheractivities

import android.app.Application
import com.example.weatheractivities.di.AppContainer
import com.example.weatheractivities.persistence.ForecastCacheStore
import com.example.weatheractivities.persistence.ForecastDatabase

class WeatherActivitiesApplication : Application() {
    val container: AppContainer by lazy {
        AppContainer(cache = ForecastCacheStore {
            ForecastDatabase.create(applicationContext).cachedForecastDao()
        })
    }
}
