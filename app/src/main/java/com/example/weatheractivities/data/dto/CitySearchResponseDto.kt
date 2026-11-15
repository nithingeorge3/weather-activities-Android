package com.example.weatheractivities.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class CitySearchResponseDto(val results: List<CityDto>? = null)
