package com.example.weatheractivities.presentation.citysearch

import com.example.weatheractivities.domain.model.City

/** Keep the original city so selection never loses coordinates, region or time zone. */
data class CityRowUiModel(val city: City) {
    val id: Int get() = city.id
    val title: String get() = city.name
    val subtitle: String = listOfNotNull(city.region, city.country)
        .filter { it.isNotEmpty() }
        .joinToString(", ")
}
