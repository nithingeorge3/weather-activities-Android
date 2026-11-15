package com.example.weatheractivities.presentation.recommendations

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.weatheractivities.domain.model.*
import com.example.weatheractivities.domain.repository.WeatherRepository
import com.example.weatheractivities.domain.usecase.GetActivityRecommendationsUseCase
import java.io.IOException
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityRecommendationsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val stores = mutableListOf<ViewModelStore>()
    private val city = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")
    private val day = ForecastDay("2026-11-15", 12.5, 6.2, 3.0, 60, 0.0, 18.0, 61)

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() {
        stores.forEach(ViewModelStore::clear)
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    @Test fun initialStateIsIdleAndRetainsCompleteCity() {
        assertEquals(ActivityRecommendationsUiState(city), model().uiState.value)
    }

    @Test fun loadShowsLoadingWhilePending() = runTest {
        val response = CompletableDeferred<List<ForecastDay>>()
        val vm = model(FakeRepository { response.await() })
        vm.load()
        runCurrent()
        assertEquals(ActivityRecommendationsStatus.Loading, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isRefreshing)
        response.complete(listOf(day))
        runCurrent()
        assertTrue(vm.uiState.value.status is ActivityRecommendationsStatus.Results)
    }

    @Test fun initialLoadForwardsCoordinatesTimezoneAndRegularPolicy() = runTest {
        val repository = FakeRepository { listOf(day) }
        model(repository).load()
        runCurrent()
        assertEquals(listOf(Request(51.5085, -0.1257, "Europe/London", ForecastLoadPolicy.REGULAR)), repository.calls)
    }

    @Test fun unavailableTimezoneRemainsNull() = runTest {
        val repository = FakeRepository { listOf(day) }
        model(repository, city.copy(timeZoneId = null)).load()
        runCurrent()
        assertNull(repository.calls.single().timeZoneId)
    }

    @Test fun resultsKeepAllFourRankingsScoresExplanationsAndDays() = runTest {
        val vm = model()
        vm.load()
        runCurrent()
        assertEquals(listOf(
            ActivityRecommendation(ActivityType.OUTDOOR_SIGHTSEEING, 85, "2026-11-15", "Good weather for outdoor sightseeing."),
            ActivityRecommendation(ActivityType.SURFING, 85, "2026-11-15", "Weather-only estimate. Wave conditions are unknown."),
            ActivityRecommendation(ActivityType.INDOOR_SIGHTSEEING, 65, "2026-11-15", "Rain makes indoor activities a good choice."),
            ActivityRecommendation(ActivityType.SKIING, 20, "2026-11-15", "Little new snow expected. Check resort conditions."),
        ), rows(vm).map { it.recommendation })
    }

    @Test fun emptyForecastProducesEmptyState() = runTest {
        val vm = model(FakeRepository { emptyList() })
        vm.load()
        runCurrent()
        assertEquals(ActivityRecommendationsStatus.Empty, vm.uiState.value.status)
    }

    @Test fun loadFailureProducesErrorMessage() = runTest {
        val vm = model(FakeRepository { throw IOException("Offline") })
        vm.load()
        runCurrent()
        assertEquals(ActivityRecommendationsStatus.Error("Offline"), vm.uiState.value.status)
        assertFalse(vm.uiState.value.showRefreshError)
    }

    @Test fun missingErrorMessageUsesScreenFallback() = runTest {
        val vm = model(FakeRepository { throw IOException() })
        vm.load()
        runCurrent()
        assertEquals(ActivityRecommendationsStatus.Error(null), vm.uiState.value.status)
    }

    @Test fun loadIfNeededDoesNotReloadOnRecomposition() = runTest {
        val repository = FakeRepository { listOf(day) }
        val vm = model(repository)
        vm.loadIfNeeded()
        vm.loadIfNeeded()
        runCurrent()
        vm.loadIfNeeded()
        runCurrent()
        assertEquals(1, repository.calls.size)
    }

    @Test fun retryAfterInitialErrorUsesRegularPolicy() = runTest {
        var fail = true
        val repository = FakeRepository { if (fail) throw IOException("Offline") else listOf(day) }
        val vm = model(repository)
        vm.load()
        runCurrent()
        fail = false
        vm.load()
        runCurrent()
        assertEquals(listOf(ForecastLoadPolicy.REGULAR, ForecastLoadPolicy.REGULAR), repository.calls.map { it.policy })
        assertTrue(vm.uiState.value.status is ActivityRecommendationsStatus.Results)
    }

    @Test fun refreshIsIgnoredOutsideResults() = runTest {
        val repository = FakeRepository { emptyList() }
        val vm = model(repository)
        vm.refresh()
        vm.load()
        vm.refresh()
        runCurrent()
        vm.refresh()
        runCurrent()
        assertEquals(1, repository.calls.size)
        val failing = FakeRepository { throw IOException() }
        val errorVm = model(failing)
        errorVm.load()
        runCurrent()
        errorVm.refresh()
        runCurrent()
        assertEquals(1, failing.calls.size)
    }

    @Test fun refreshUsesRefreshPolicyAndKeepsRowsVisible() = runTest {
        val pending = CompletableDeferred<List<ForecastDay>>()
        val repository = FakeRepository { if (it == ForecastLoadPolicy.REGULAR) listOf(day) else pending.await() }
        val vm = model(repository)
        vm.load()
        runCurrent()
        val original = vm.uiState.value.status
        vm.refresh()
        runCurrent()
        assertEquals(original, vm.uiState.value.status)
        assertTrue(vm.uiState.value.isRefreshing)
        assertEquals(Request(city.latitude, city.longitude, city.timeZoneId, ForecastLoadPolicy.REFRESH), repository.calls.last())
        pending.complete(listOf(day.copy(date = "2026-11-16")))
        runCurrent()
        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(List(4) { "2026-11-16" }, rows(vm).map { it.recommendation.bestDay })
    }

    @Test fun successfulEmptyRefreshProducesEmptyState() = runTest {
        val vm = model(FakeRepository { if (it == ForecastLoadPolicy.REGULAR) listOf(day) else emptyList() })
        vm.load()
        runCurrent()
        vm.refresh()
        runCurrent()
        assertEquals(ActivityRecommendationsStatus.Empty, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test fun refreshFailurePreservesResultsAndShowsAlert() = runTest {
        val vm = model(FakeRepository { if (it == ForecastLoadPolicy.REGULAR) listOf(day) else throw IOException("Offline") })
        vm.load()
        runCurrent()
        val original = vm.uiState.value.status
        vm.refresh()
        runCurrent()
        assertSame(original, vm.uiState.value.status)
        assertTrue(vm.uiState.value.showRefreshError)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test fun dismissingRefreshErrorDoesNotChangeResults() = runTest {
        val vm = model(FakeRepository { if (it == ForecastLoadPolicy.REGULAR) listOf(day) else throw IOException() })
        vm.load()
        runCurrent()
        vm.refresh()
        runCurrent()
        val original = vm.uiState.value.status
        vm.dismissRefreshError()
        assertFalse(vm.uiState.value.showRefreshError)
        assertSame(original, vm.uiState.value.status)
    }

    @Test fun nextRefreshClearsOldAlertAndCanRecover() = runTest {
        var fail = true
        val vm = model(FakeRepository {
            if (it == ForecastLoadPolicy.REFRESH && fail) throw IOException()
            listOf(day)
        })
        vm.load()
        runCurrent()
        vm.refresh()
        runCurrent()
        fail = false
        vm.refresh()
        assertFalse(vm.uiState.value.showRefreshError)
        runCurrent()
        assertTrue(vm.uiState.value.status is ActivityRecommendationsStatus.Results)
        assertFalse(vm.uiState.value.showRefreshError)
    }

    @Test fun repeatedRefreshGestureDoesNotStartOverlappingCalls() = runTest {
        val pending = CompletableDeferred<List<ForecastDay>>()
        val repository = FakeRepository { if (it == ForecastLoadPolicy.REGULAR) listOf(day) else pending.await() }
        val vm = model(repository)
        vm.load()
        runCurrent()
        vm.refresh()
        vm.refresh()
        runCurrent()
        assertEquals(2, repository.calls.size)
        pending.complete(listOf(day))
        runCurrent()
    }

    @Test fun loadCancellationPropagatesAndNeverShowsAnError() = runTest {
        lateinit var job: Job
        val vm = model(FakeRepository {
            job = currentCoroutineContext().job
            throw CancellationException("Cancelled")
        })
        vm.load()
        runCurrent()
        assertTrue(job.isCancelled)
        assertEquals(ActivityRecommendationsStatus.Idle, vm.uiState.value.status)
        assertFalse(vm.uiState.value.showRefreshError)
    }

    @Test fun refreshCancellationPreservesRowsAndStopsIndicatorWithoutAlert() = runTest {
        lateinit var refreshJob: Job
        val vm = model(FakeRepository {
            if (it == ForecastLoadPolicy.REFRESH) {
                refreshJob = currentCoroutineContext().job
                throw CancellationException("Cancelled")
            }
            listOf(day)
        })
        vm.load()
        runCurrent()
        val original = vm.uiState.value.status
        vm.refresh()
        runCurrent()
        assertTrue(refreshJob.isCancelled)
        assertSame(original, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isRefreshing)
        assertFalse(vm.uiState.value.showRefreshError)
    }

    @Test fun newLoadCancelsThePreviousRequest() = runTest {
        var first = true
        var cancelled = false
        val vm = model(FakeRepository {
            if (first) {
                first = false
                try { awaitCancellation() } finally { cancelled = true }
            }
            listOf(day)
        })
        vm.load()
        runCurrent()
        vm.load()
        runCurrent()
        assertTrue(cancelled)
        assertTrue(vm.uiState.value.status is ActivityRecommendationsStatus.Results)
    }

    @Test fun lateSuccessCannotOverwriteNewerResults() = runTest {
        lateinit var old: Continuation<List<ForecastDay>>
        var first = true
        val vm = model(FakeRepository {
            if (first) { first = false; suspendCoroutine { old = it } }
            else listOf(day.copy(date = "2026-11-16"))
        })
        vm.load()
        runCurrent()
        vm.load()
        runCurrent()
        old.resume(listOf(day))
        runCurrent()
        assertEquals(List(4) { "2026-11-16" }, rows(vm).map { it.recommendation.bestDay })
    }

    @Test fun lateFailureCannotOverwriteNewerResults() = runTest {
        lateinit var old: Continuation<List<ForecastDay>>
        var first = true
        val vm = model(FakeRepository {
            if (first) { first = false; suspendCoroutine { old = it } } else listOf(day)
        })
        vm.load()
        runCurrent()
        vm.load()
        runCurrent()
        old.resumeWithException(IOException("Old error"))
        runCurrent()
        assertTrue(vm.uiState.value.status is ActivityRecommendationsStatus.Results)
        assertFalse(vm.uiState.value.showRefreshError)
    }

    @Test fun poppingDestinationCancelsPendingLoadWhenStoreClears() = runTest {
        var cancelled = false
        val vm = model(FakeRepository { try { awaitCancellation() } finally { cancelled = true } })
        vm.load()
        runCurrent()
        stores.single().clear()
        runCurrent()
        assertTrue(cancelled)
        assertFalse(vm.uiState.value.status is ActivityRecommendationsStatus.Error)
    }

    @Test fun clearingDestinationDuringRefreshDoesNotShowRefreshFailure() = runTest {
        var cancelled = false
        val vm = model(FakeRepository {
            if (it == ForecastLoadPolicy.REFRESH) {
                try { awaitCancellation() } finally { cancelled = true }
            }
            listOf(day)
        })
        vm.load()
        runCurrent()
        vm.refresh()
        runCurrent()
        stores.single().clear()
        runCurrent()
        assertTrue(cancelled)
        assertFalse(vm.uiState.value.showRefreshError)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    private fun rows(vm: ActivityRecommendationsViewModel) =
        (vm.uiState.value.status as ActivityRecommendationsStatus.Results).rows

    private fun model(repository: WeatherRepository = FakeRepository { listOf(day) }, selected: City = city): ActivityRecommendationsViewModel {
        val store = ViewModelStore().also(stores::add)
        return ViewModelProvider.create(store, ActivityRecommendationsViewModel.factory(selected, GetActivityRecommendationsUseCase(repository)))[ActivityRecommendationsViewModel::class]
    }

    private data class Request(val latitude: Double, val longitude: Double, val timeZoneId: String?, val policy: ForecastLoadPolicy)
    private class FakeRepository(private val response: suspend (ForecastLoadPolicy) -> List<ForecastDay>) : WeatherRepository {
        val calls = mutableListOf<Request>()
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?, policy: ForecastLoadPolicy): List<ForecastDay> {
            calls += Request(latitude, longitude, timeZoneId, policy)
            return response(policy)
        }
    }
}
