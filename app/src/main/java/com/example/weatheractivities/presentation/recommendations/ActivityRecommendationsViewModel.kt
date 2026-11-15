package com.example.weatheractivities.presentation.recommendations

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.domain.usecase.GetActivityRecommendationsUseCase
import com.example.weatheractivities.presentation.presentationMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ActivityRecommendationsViewModel(
    private val city: City,
    private val useCase: GetActivityRecommendationsUseCase,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ActivityRecommendationsUiState(city))
    val uiState = mutableUiState.asStateFlow()
    private var requestJob: Job? = null
    private var requestVersion = 0L

    @MainThread
    fun loadIfNeeded() {
        if (uiState.value.status == ActivityRecommendationsStatus.Idle) load()
    }

    @MainThread
    fun load() = request(ForecastLoadPolicy.REGULAR)

    @MainThread
    fun refresh() {
        if (uiState.value.status !is ActivityRecommendationsStatus.Results || uiState.value.isRefreshing) return
        request(ForecastLoadPolicy.REFRESH)
    }

    @MainThread
    fun dismissRefreshError() {
        mutableUiState.update { it.copy(showRefreshError = false) }
    }

    private fun request(policy: ForecastLoadPolicy) {
        val previous = uiState.value
        val refreshing = policy == ForecastLoadPolicy.REFRESH
        val version = ++requestVersion
        requestJob?.cancel()
        mutableUiState.update {
            it.copy(
                status = if (refreshing) it.status else ActivityRecommendationsStatus.Loading,
                isRefreshing = refreshing,
                showRefreshError = false,
            )
        }
        requestJob = viewModelScope.launch {
            try {
                val rows = useCase.execute(city.latitude, city.longitude, city.timeZoneId, policy)
                    .map(::ActivityRecommendationRowUiModel)
                currentCoroutineContext().ensureActive()
                if (version == requestVersion) {
                    mutableUiState.update {
                        it.copy(
                            status = if (rows.isEmpty()) ActivityRecommendationsStatus.Empty
                                else ActivityRecommendationsStatus.Results(rows),
                            isRefreshing = false,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                if (version == requestVersion) {
                    mutableUiState.update {
                        it.copy(
                            status = previous.status.takeUnless { status -> status == ActivityRecommendationsStatus.Loading }
                                ?: ActivityRecommendationsStatus.Idle,
                            isRefreshing = false,
                        )
                    }
                }
                throw cancelled
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                if (version == requestVersion) {
                    mutableUiState.update {
                        it.copy(
                            status = if (refreshing) it.status else ActivityRecommendationsStatus.Error(
                                error.presentationMessage(),
                            ),
                            isRefreshing = false,
                            showRefreshError = refreshing,
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun factory(city: City, useCase: GetActivityRecommendationsUseCase): ViewModelProvider.Factory =
            viewModelFactory { initializer { ActivityRecommendationsViewModel(city, useCase) } }
    }
}
