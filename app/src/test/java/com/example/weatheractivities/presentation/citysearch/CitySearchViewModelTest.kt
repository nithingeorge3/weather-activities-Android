package com.example.weatheractivities.presentation.citysearch

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.repository.CityRepository
import com.example.weatheractivities.domain.usecase.SearchCitiesUseCase
import java.io.IOException
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CitySearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val stores = mutableListOf<ViewModelStore>()
    private val london = City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")
    private val canadianLondon = City(6058560, "London", "Canada", "Ontario", 42.9849, -81.2453, "America/Toronto")

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() {
        stores.forEach(ViewModelStore::clear)
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    @Test fun initialStateIsIdleWithEmptyQuery() {
        assertEquals(CitySearchUiState(), viewModel().uiState.value)
    }

    @Test fun emptyQueryDisablesSearch() {
        assertFalse(viewModel().uiState.value.canSearch)
    }

    @Test fun oneCharacterDisablesSearch() {
        val vm = viewModel()
        vm.onQueryChanged("L")
        assertFalse(vm.uiState.value.canSearch)
    }

    @Test fun twoCharactersEnableSearch() {
        val vm = viewModel()
        vm.onQueryChanged("Lo")
        assertTrue(vm.uiState.value.canSearch)
    }

    @Test fun whitespaceValidationMatchesIos() {
        val vm = viewModel()
        for (query in listOf(" ", "\t\r\n", " L ", "\u00a0L\u0085")) {
            vm.onQueryChanged(query)
            assertFalse(query, vm.uiState.value.canSearch)
        }
        vm.onQueryChanged("\u2003 Lo\n")
        assertTrue(vm.uiState.value.canSearch)
    }

    @Test fun validationUsesCharactersInsteadOfUtf16Length() {
        val vm = viewModel()
        for (query in listOf("😀", "e\u0301")) {
            vm.onQueryChanged(query)
            assertFalse(vm.uiState.value.canSearch)
        }
        vm.onQueryChanged("e\u0301x")
        assertTrue(vm.uiState.value.canSearch)
    }

    @Test fun editingQueryDoesNotSearchAutomatically() = runTest {
        val repository = FakeRepository { listOf(london) }
        val vm = viewModel(repository)
        vm.onQueryChanged("London")
        runCurrent()
        assertEquals("London", vm.uiState.value.query)
        assertEquals(CitySearchStatus.Idle, vm.uiState.value.status)
        assertTrue(repository.queries.isEmpty())
    }

    @Test fun invalidInputCannotStartSearch() = runTest {
        val repository = FakeRepository { error("Must not be called") }
        val vm = viewModel(repository)
        for (query in listOf("", " L ", "\n")) {
            vm.onQueryChanged(query)
            vm.search()
        }
        runCurrent()
        assertTrue(repository.queries.isEmpty())
        assertEquals(CitySearchStatus.Idle, vm.uiState.value.status)
    }

    @Test fun trimsSubmittedQueryWhileKeepingTypedText() = runTest {
        val repository = FakeRepository { listOf(london) }
        val vm = viewModel(repository)
        vm.onQueryChanged("  London \n")
        vm.search()
        runCurrent()
        assertEquals(listOf("London"), repository.queries)
        assertEquals("  London \n", vm.uiState.value.query)
    }

    @Test fun successPreservesIosOrderSubtitlesAndAllSelectionFields() = runTest {
        val vm = viewModel(FakeRepository { listOf(london, canadianLondon) })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        val rows = (vm.uiState.value.status as CitySearchStatus.Results).cities
        assertEquals(listOf(2643743, 6058560), rows.map { it.id })
        assertEquals(listOf("London", "London"), rows.map { it.title })
        assertEquals(listOf("England, United Kingdom", "Ontario, Canada"), rows.map { it.subtitle })
        assertEquals(listOf(london, canadianLondon), rows.map { it.city })
    }

    @Test fun rowSubtitleOmitsOnlyAbsentOrEmptyParts() {
        val cases = listOf(
            london.copy(region = null) to "United Kingdom",
            london.copy(region = "") to "United Kingdom",
            london.copy(country = "") to "England",
            london.copy(region = null, country = "") to "",
            london.copy(region = " ", country = "Canada") to " , Canada",
        )
        cases.forEach { (city, expected) -> assertEquals(expected, CityRowUiModel(city).subtitle) }
    }

    @Test fun emptyResultsProduceEmptyState() = runTest {
        val vm = viewModel(FakeRepository { emptyList() })
        vm.onQueryChanged("UnknownCity")
        vm.search()
        runCurrent()
        assertEquals(CitySearchStatus.Empty, vm.uiState.value.status)
    }

    @Test fun repositoryFailureProducesErrorWithMessage() = runTest {
        val vm = viewModel(FakeRepository { throw IOException("Network unavailable") })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        assertEquals(CitySearchStatus.Error("Network unavailable"), vm.uiState.value.status)
    }

    @Test fun missingErrorMessageUsesPresentationFallback() = runTest {
        val vm = viewModel(FakeRepository { throw IOException() })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        assertEquals(CitySearchStatus.Error(null), vm.uiState.value.status)
    }

    @Test fun loadingIsVisibleWhileRequestIsPending() = runTest {
        val pending = CompletableDeferred<List<City>>()
        val vm = viewModel(FakeRepository { pending.await() })
        vm.onQueryChanged("London")
        vm.search()
        assertEquals(CitySearchStatus.Loading, vm.uiState.value.status)
        runCurrent()
        assertEquals(CitySearchStatus.Loading, vm.uiState.value.status)
        assertTrue(vm.uiState.value.canSearch)
        pending.complete(listOf(london))
        runCurrent()
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(london))), vm.uiState.value.status)
    }

    @Test fun completionDoesNotOverwriteQueryEditedWhileLoading() = runTest {
        val pending = CompletableDeferred<List<City>>()
        val vm = viewModel(FakeRepository { pending.await() })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        vm.onQueryChanged("Paris")
        pending.complete(listOf(london))
        runCurrent()
        assertEquals("Paris", vm.uiState.value.query)
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(london))), vm.uiState.value.status)
    }

    @Test fun cancellationIsRethrownInsteadOfBecomingAnError() = runTest {
        lateinit var job: Job
        val vm = viewModel(FakeRepository {
            job = currentCoroutineContext().job
            throw CancellationException("Cancelled")
        })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        assertTrue(job.isCancelled)
        assertEquals(CitySearchStatus.Idle, vm.uiState.value.status)
        assertEquals("London", vm.uiState.value.query)
    }

    @Test fun aLaterSearchStillWorksAfterCancellation() = runTest {
        var first = true
        val vm = viewModel(FakeRepository {
            if (first) { first = false; throw CancellationException("Cancelled") }
            listOf(london)
        })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        vm.search()
        runCurrent()
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(london))), vm.uiState.value.status)
    }

    @Test fun supersededRequestIsCancelled() = runTest {
        var firstCancelled = false
        val repository = FakeRepository { query ->
            if (query == "London") {
                try { awaitCancellation() } finally { firstCancelled = true }
            }
            listOf(canadianLondon)
        }
        val vm = viewModel(repository)
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        vm.onQueryChanged("Ontario")
        vm.search()
        runCurrent()
        assertTrue(firstCancelled)
        assertEquals(listOf("London", "Ontario"), repository.queries)
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(canadianLondon))), vm.uiState.value.status)
    }

    @Test fun sameQueryCanBeExplicitlySearchedAgain() = runTest {
        var count = 0
        val repository = FakeRepository { if (++count == 1) listOf(london) else listOf(canadianLondon) }
        val vm = viewModel(repository)
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        vm.search()
        runCurrent()
        assertEquals(listOf("London", "London"), repository.queries)
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(canadianLondon))), vm.uiState.value.status)
    }

    @Test fun rapidSubmissionsOnlyExecuteTheLatestScheduledRequest() = runTest {
        val repository = FakeRepository { listOf(london) }
        val vm = viewModel(repository)
        vm.onQueryChanged("First")
        vm.search()
        vm.onQueryChanged("Last")
        vm.search()
        runCurrent()
        assertEquals(listOf("Last"), repository.queries)
    }

    @Test fun cancelledRequestReturningLateCannotOverwriteNewResults() = runTest {
        lateinit var old: Continuation<List<City>>
        val vm = viewModel(FakeRepository { query ->
            if (query == "Old") suspendCoroutine { old = it } else listOf(canadianLondon)
        })
        vm.onQueryChanged("Old")
        vm.search()
        runCurrent()
        vm.onQueryChanged("New")
        vm.search()
        runCurrent()
        old.resume(listOf(london))
        runCurrent()
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(canadianLondon))), vm.uiState.value.status)
    }

    @Test fun cancelledRequestFailingLateCannotOverwriteNewResults() = runTest {
        lateinit var old: Continuation<List<City>>
        val vm = viewModel(FakeRepository { query ->
            if (query == "Old") suspendCoroutine { old = it } else listOf(canadianLondon)
        })
        vm.onQueryChanged("Old")
        vm.search()
        runCurrent()
        vm.onQueryChanged("New")
        vm.search()
        runCurrent()
        old.resumeWithException(IOException("Old error"))
        runCurrent()
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(canadianLondon))), vm.uiState.value.status)
    }

    @Test fun clearingViewModelCancelsItsWork() = runTest {
        var cancelled = false
        val vm = viewModel(FakeRepository {
            try { awaitCancellation() } finally { cancelled = true }
        })
        vm.onQueryChanged("London")
        vm.search()
        runCurrent()
        stores.single().clear()
        runCurrent()
        assertTrue(cancelled)
        assertFalse(vm.uiState.value.status is CitySearchStatus.Error)
    }

    @Test fun viewModelStoreRetainsQueryAndResultsAcrossRecreation() = runTest {
        val store = ViewModelStore().also(stores::add)
        val factory = CitySearchViewModel.factory(SearchCitiesUseCase(FakeRepository { listOf(london) }))
        val first = ViewModelProvider.create(store, factory)[CitySearchViewModel::class]
        first.onQueryChanged("London")
        first.search()
        runCurrent()
        val recreated = ViewModelProvider.create(store, factory)[CitySearchViewModel::class]
        assertSame(first, recreated)
        assertEquals("London", recreated.uiState.value.query)
        assertEquals(CitySearchStatus.Results(listOf(CityRowUiModel(london))), recreated.uiState.value.status)
    }

    private fun viewModel(repository: CityRepository = FakeRepository { emptyList() }): CitySearchViewModel {
        val store = ViewModelStore().also(stores::add)
        return ViewModelProvider.create(store, CitySearchViewModel.factory(SearchCitiesUseCase(repository)))[CitySearchViewModel::class]
    }

    private class FakeRepository(private val response: suspend (String) -> List<City>) : CityRepository {
        val queries = mutableListOf<String>()
        override suspend fun searchCities(query: String): List<City> {
            queries += query
            return response(query)
        }
    }
}
