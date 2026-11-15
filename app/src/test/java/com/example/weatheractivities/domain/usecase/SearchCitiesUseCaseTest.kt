package com.example.weatheractivities.domain.usecase

import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.repository.CityRepository
import com.example.weatheractivities.expectFailure
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SearchCitiesUseCaseTest {
    @Test
    fun trimsWhitespaceBeforeCallingRepository() = runTest {
        val repository = FakeCityRepository()
        SearchCitiesUseCase(repository).execute(" \tLondon\r\n ")
        assertEquals(listOf("London"), repository.queries)
    }

    @Test
    fun trimsUnicodeSpacesAndNextLineCharacters() = runTest {
        val repository = FakeCityRepository()
        SearchCitiesUseCase(repository).execute("\u00A0\u2003\u0085Paris\u0085\u2028\u3000")
        assertEquals(listOf("Paris"), repository.queries)
    }

    @Test
    fun rejectsShortOrEmptyQueriesWithoutCallingRepository() = runTest {
        val repository = FakeCityRepository()
        val useCase = SearchCitiesUseCase(repository)
        for (query in listOf("", " ", "\n\t", " L ")) {
            expectFailure<QueryTooShortException> { useCase.execute(query) }
        }
        assertEquals(emptyList<String>(), repository.queries)
    }

    @Test
    fun acceptsExactlyTwoCharacters() = runTest {
        val repository = FakeCityRepository()
        val useCase = SearchCitiesUseCase(repository)
        useCase.execute(" La ")
        useCase.execute("東京")
        assertEquals(listOf("La", "東京"), repository.queries)
    }

    @Test
    fun combiningMarkDoesNotTurnOneCharacterIntoTwo() = runTest {
        val repository = FakeCityRepository()
        val useCase = SearchCitiesUseCase(repository)
        expectFailure<QueryTooShortException> { useCase.execute("e\u0301") }
        useCase.execute("e\u0301x")
        assertEquals(listOf("e\u0301x"), repository.queries)
    }

    @Test
    fun surrogatePairDoesNotTurnOneCharacterIntoTwo() = runTest {
        val repository = FakeCityRepository()
        expectFailure<QueryTooShortException> { SearchCitiesUseCase(repository).execute("😀") }
        assertEquals(emptyList<String>(), repository.queries)
    }

    @Test
    fun preservesInternalSpacingAndCase() = runTest {
        val repository = FakeCityRepository()
        SearchCitiesUseCase(repository).execute("  New  York  ")
        assertEquals(listOf("New  York"), repository.queries)
    }

    @Test
    fun returnsRepositoryResultsUnchanged() = runTest {
        val cities = listOf(City(1, "London", "", null, 51.5, -0.12, null))
        val result = SearchCitiesUseCase(FakeCityRepository(cities)).execute("London")
        assertSame(cities, result)
    }

    @Test
    fun emptyRepositoryResultStaysEmpty() = runTest {
        assertEquals(emptyList<City>(), SearchCitiesUseCase(FakeCityRepository()).execute("Unknown"))
    }

    @Test
    fun repositoryFailurePropagatesUnchanged() = runTest {
        val error = IOException("offline")
        val useCase = SearchCitiesUseCase(FakeCityRepository(error = error))
        assertSame(error, expectFailure<IOException> { useCase.execute("London") })
    }

    @Test
    fun cancellationPropagatesUnchanged() = runTest {
        val error = CancellationException("cancelled")
        val useCase = SearchCitiesUseCase(FakeCityRepository(error = error))
        assertSame(error, expectFailure<CancellationException> { useCase.execute("London") })
    }

    private class FakeCityRepository(
        private val cities: List<City> = emptyList(),
        private val error: Exception? = null,
    ) : CityRepository {
        val queries = mutableListOf<String>()
        override suspend fun searchCities(query: String): List<City> {
            queries += query
            error?.let { throw it }
            return cities
        }
    }
}
