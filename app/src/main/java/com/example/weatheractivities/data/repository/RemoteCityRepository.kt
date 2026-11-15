package com.example.weatheractivities.data.repository

import com.example.weatheractivities.data.mapper.toDomain
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.repository.CityRepository
import com.example.weatheractivities.networking.CityService

class RemoteCityRepository(private val service: CityService) : CityRepository {
    override suspend fun searchCities(query: String): List<City> =
        service.searchCities(query).map { it.toDomain() }
}
