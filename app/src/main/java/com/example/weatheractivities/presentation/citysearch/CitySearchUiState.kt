package com.example.weatheractivities.presentation.citysearch

import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase

data class CitySearchUiState(
    val query: String = "",
    val status: CitySearchStatus = CitySearchStatus.Idle,
) {
    val canSearch: Boolean get() = SearchCitiesUseCase.isValidQuery(query)
}

sealed interface CitySearchStatus {
    data object Idle : CitySearchStatus
    data object Loading : CitySearchStatus
    data class Results(val cities: List<CityRowUiModel>) : CitySearchStatus
    data object Empty : CitySearchStatus
    data class Error(val message: String?) : CitySearchStatus
}
