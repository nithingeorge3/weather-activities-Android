package com.example.weatheractivities.networking

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Shared HTTP client, two API hosts. Inject URLs/client to exercise the real converter in tests. */
class OpenMeteoServices(
    client: OkHttpClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build(),
    geocodingBaseUrl: String = "https://geocoding-api.open-meteo.com/",
    forecastBaseUrl: String = "https://api.open-meteo.com/",
) {
    private val json = Json { ignoreUnknownKeys = true }

    val cityService: CityService = RetrofitCityService(
        retrofit(geocodingBaseUrl, client).create(CityApi::class.java),
    )
    val forecastService: ForecastService = RetrofitForecastService(
        retrofit(forecastBaseUrl, client).create(ForecastApi::class.java),
    )

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
