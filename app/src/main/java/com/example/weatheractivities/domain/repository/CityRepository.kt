package com.example.weatheractivities.domain.repository

import com.example.weatheractivities.domain.model.City

interface CityRepository {
    suspend fun searchCities(query: String): List<City>
}
