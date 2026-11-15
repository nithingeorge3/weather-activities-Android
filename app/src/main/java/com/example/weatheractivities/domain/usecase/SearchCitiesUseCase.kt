package com.example.weatheractivities.domain.usecase

import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.domain.repository.CityRepository
import java.text.BreakIterator
import java.util.Locale

class QueryTooShortException : IllegalArgumentException("Enter at least two characters to search.")

class SearchCitiesUseCase(private val repository: CityRepository) {
    suspend fun execute(query: String): List<City> {
        val trimmed = trimmedQuery(query)
        if (!isValidQuery(trimmed)) throw QueryTooShortException()
        return repository.searchCities(trimmed)
    }

    companion object {
        // Shared by execution and button enablement so their validation cannot drift.
        fun isValidQuery(query: String): Boolean {
            val characters = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(trimmedQuery(query)) }
            return characters.next() != BreakIterator.DONE && characters.next() != BreakIterator.DONE
        }

        private fun trimmedQuery(query: String): String = query.trim {
            Character.isSpaceChar(it) || it in '\u0009'..'\u000D' || it == '\u0085'
        }
    }
}
