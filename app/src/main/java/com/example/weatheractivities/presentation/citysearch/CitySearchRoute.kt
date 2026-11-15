package com.example.weatheractivities.presentation.citysearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase

@Composable
fun CitySearchRoute(
    searchCities: SearchCitiesUseCase,
    onCitySelected: (City) -> Unit,
    modifier: Modifier = Modifier,
) {
    val factory = remember(searchCities) { CitySearchViewModel.factory(searchCities) }
    val viewModel: CitySearchViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    CitySearchScreen(
        state = state,
        onQueryChanged = viewModel::onQueryChanged,
        onSearch = viewModel::search,
        onCitySelected = onCitySelected,
        modifier = modifier,
    )
}
