package com.example.weatheractivities.networking

import com.example.weatheractivities.data.dto.ForecastResponseDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface ForecastService {
    suspend fun getForecast(
        latitude: Double,
        longitude: Double,
        timeZoneId: String?,
    ): ForecastResponseDto
}

internal class RetrofitForecastService(private val api: ForecastApi) : ForecastService {
    override suspend fun getForecast(
        latitude: Double,
        longitude: Double,
        timeZoneId: String?,
    ): ForecastResponseDto = api.getForecast(latitude, longitude, timeZoneId ?: "auto").requireBody()
}

private const val DAILY_FIELDS = "temperature_2m_max,temperature_2m_min,precipitation_sum," +
    "precipitation_probability_max,snowfall_sum,wind_speed_10m_max,weather_code"

internal interface ForecastApi {
    @GET("v1/forecast?forecast_days=7&daily=$DAILY_FIELDS")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("timezone") timeZoneId: String,
    ): Response<ForecastResponseDto>
}
