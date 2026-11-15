package com.example.weatheractivities.di

import com.example.weatheractivities.data.repository.RemoteCityRepository
import com.example.weatheractivities.data.repository.RemoteWeatherRepository
import com.example.weatheractivities.domain.repository.CityRepository
import com.example.weatheractivities.domain.repository.WeatherRepository
import com.example.weatheractivities.domain.usecase.GetActivityRecommendationsUseCase
import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase
import com.example.weatheractivities.networking.CityService
import com.example.weatheractivities.networking.ForecastService
import com.example.weatheractivities.networking.OpenMeteoServices
import com.example.weatheractivities.persistence.ForecastCache

class AppContainer(cityService: CityService, forecastService: ForecastService, cache: ForecastCache? = null) {
    constructor(services: OpenMeteoServices = OpenMeteoServices(), cache: ForecastCache? = null) :
        this(services.cityService, services.forecastService, cache)

    val cityRepository: CityRepository = RemoteCityRepository(cityService)
    val weatherRepository: WeatherRepository = RemoteWeatherRepository(forecastService, cache)
    val searchCities = SearchCitiesUseCase(cityRepository)
    val getActivityRecommendations = GetActivityRecommendationsUseCase(weatherRepository)
}
