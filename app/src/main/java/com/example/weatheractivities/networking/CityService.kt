package com.example.weatheractivities.networking

import com.example.weatheractivities.data.dto.CityDto
import com.example.weatheractivities.data.dto.CitySearchResponseDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface CityService {
    suspend fun searchCities(query: String): List<CityDto>
}

internal class RetrofitCityService(private val api: CityApi) : CityService {
    override suspend fun searchCities(query: String): List<CityDto> =
        api.searchCities(query).requireBody().results.orEmpty()
}

internal interface CityApi {
    @GET("v1/search?count=10&language=en")
    suspend fun searchCities(@Query("name") query: String): Response<CitySearchResponseDto>
}
