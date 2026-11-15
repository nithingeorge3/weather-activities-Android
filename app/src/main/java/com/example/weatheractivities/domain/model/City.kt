package com.example.weatheractivities.domain.model

data class City(
    val id: Int,
    val name: String,
    val country: String,
    val region: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String?,
)
