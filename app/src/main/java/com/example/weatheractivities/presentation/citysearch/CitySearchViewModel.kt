package com.example.weatheractivities.presentation.citysearch

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase
import com.example.weatheractivities.presentation.presentationMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CitySearchViewModel(private val searchCities: SearchCitiesUseCase) : ViewModel() {
    private val mutableUiState = MutableStateFlow(CitySearchUiState())
    val uiState = mutableUiState.asStateFlow()

    private var searchJob: Job? = null
    private var requestVersion = 0L

    @MainThread
    fun onQueryChanged(query: String) {
        mutableUiState.update { it.copy(query = query) }
    }

    @MainThread
    fun search() {
        val snapshot = uiState.value
        if (!snapshot.canSearch) return

        val version = ++requestVersion
        searchJob?.cancel()
        mutableUiState.update { it.copy(status = CitySearchStatus.Loading) }
        searchJob = viewModelScope.launch {
            try {
                val rows = searchCities.execute(snapshot.query).map(::CityRowUiModel)
                currentCoroutineContext().ensureActive()
                if (version == requestVersion) {
                    mutableUiState.update {
                        it.copy(status = if (rows.isEmpty()) CitySearchStatus.Empty else CitySearchStatus.Results(rows))
                    }
                }
            } catch (cancelled: CancellationException) {
                // An older job must not clear the loading/results state of its replacement.
                if (version == requestVersion) {
                    mutableUiState.update { it.copy(status = CitySearchStatus.Idle) }
                }
                throw cancelled
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                if (version == requestVersion) {
                    mutableUiState.update {
                        it.copy(status = CitySearchStatus.Error(error.presentationMessage()))
                    }
                }
            }
        }
    }

    companion object {
        fun factory(searchCities: SearchCitiesUseCase): ViewModelProvider.Factory = viewModelFactory {
            initializer { CitySearchViewModel(searchCities) }
        }
    }
}
