package com.example.weatheractivities.presentation.recommendations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.usecase.GetActivityRecommendationsUseCase

@Composable
fun ActivityRecommendationsRoute(
    city: City,
    useCase: GetActivityRecommendationsUseCase,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val factory = remember(city, useCase) { ActivityRecommendationsViewModel.factory(city, useCase) }
    val viewModel: ActivityRecommendationsViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.loadIfNeeded() }

    ActivityRecommendationsScreen(
        state, onBack, viewModel::load, viewModel::refresh, viewModel::dismissRefreshError, modifier,
    )
}
