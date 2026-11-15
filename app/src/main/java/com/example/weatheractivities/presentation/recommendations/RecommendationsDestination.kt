package com.example.weatheractivities.presentation.recommendations

import com.example.weatheractivities.domain.model.City
import kotlinx.serialization.Serializable

/** Only the small selected-city value crosses navigation; domain stays serialization-free. */
@Serializable
data class RecommendationsDestination(
    val id: Int,
    val name: String,
    val country: String,
    val region: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String?,
) {
    fun toCity(): City = City(id, name, country, region, latitude, longitude, timeZoneId)

    companion object {
        fun from(city: City): RecommendationsDestination = RecommendationsDestination(
            city.id, city.name, city.country, city.region, city.latitude, city.longitude, city.timeZoneId,
        )
    }
}
