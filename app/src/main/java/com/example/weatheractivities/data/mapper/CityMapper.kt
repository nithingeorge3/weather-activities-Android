package com.example.weatheractivities.data.mapper

import com.example.weatheractivities.data.dto.CityDto
import com.example.weatheractivities.domain.model.City

fun CityDto.toDomain(): City = City(
    id = id,
    name = name,
    country = country ?: "",
    region = admin1,
    latitude = latitude,
    longitude = longitude,
    timeZoneId = timezone,
)
