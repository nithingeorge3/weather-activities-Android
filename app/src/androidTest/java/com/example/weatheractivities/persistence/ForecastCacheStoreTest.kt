package com.example.weatheractivities.persistence

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.weatheractivities.data.dto.DailyForecastDto
import com.example.weatheractivities.data.dto.ForecastResponseDto
import com.example.weatheractivities.data.repository.RemoteWeatherRepository
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.networking.ForecastService
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ForecastCacheStoreTest {
    private lateinit var database: ForecastDatabase
    private lateinit var dao: CachedForecastDao
    private lateinit var store: ForecastCacheStore
    private val instant = Instant.ofEpochMilli(1_800_000_000_123)
    private val day = ForecastDay("2026-11-15", 12.5, 6.2, 3.0, 60, 0.0, 18.0, 61)
    private val key = ForecastCacheKey.make(51.5, -0.12, "Europe/London")
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, ForecastDatabase::class.java).build()
        dao = database.cachedForecastDao()
        store = ForecastCacheStore { dao }
    }

    @After fun tearDown() { database.close() }

    @Test fun missingEntryReturnsNull() = runBlocking {
        assertNull(store.load("missing"))
    }

    @Test fun iosFixtureRoundTripsEveryFieldAndTimestamp() = runBlocking {
        store.save(listOf(day), key, instant)
        assertEquals(CachedForecast(listOf(day), instant), store.load(key))
    }

    @Test fun sameKeyUpdatesPayloadAndTimestampWithoutAddingRows() = runBlocking {
        store.save(listOf(day), key, instant)
        val updated = day.copy(date = "2026-11-16", temperatureMax = 22.5)
        store.save(listOf(updated), key, instant.plusSeconds(3600))
        assertEquals(CachedForecast(listOf(updated), instant.plusSeconds(3600)), store.load(key))
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM cached_forecasts").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
    }

    @Test fun coordinatesAndTimezonesHaveSeparateEntries() = runBlocking {
        val keys = listOf(key, ForecastCacheKey.make(42.9849, -81.2453, "America/Toronto"),
            ForecastCacheKey.make(51.5, -0.12, null))
        keys.forEachIndexed { index, cacheKey ->
            store.save(listOf(day.copy(temperatureMax = index.toDouble())), cacheKey, instant)
        }
        keys.forEachIndexed { index, cacheKey ->
            assertEquals(index.toDouble(), store.load(cacheKey)?.days?.single()?.temperatureMax)
        }
    }

    @Test fun missingValuesAndOriginalOrderSurviveBeyondSevenDays() = runBlocking {
        val days = List(8) { ForecastDay("2026-11-${22 - it}") }
        store.save(days, key, instant)
        assertEquals(CachedForecast(days, instant), store.load(key))
    }

    @Test fun storeCanRoundTripEmptyPayloadButRepositoryRejectsItAsFallback() = runBlocking {
        store.save(emptyList(), key, instant)
        assertEquals(CachedForecast(emptyList(), instant), store.load(key))
        val offline = IOException("offline")
        assertSame(offline, failure<IOException> { fetch(repository(failingService(offline))) })
    }

    @Test fun corruptPayloadFailsLoadAndPreservesOriginalNetworkError() = runBlocking {
        dao.save(CachedForecastEntity(key, "not JSON", instant.toEpochMilli()))
        failure<SerializationException> { store.load(key) }
        val offline = IOException("offline")
        assertSame(offline, failure<IOException> { fetch(repository(failingService(offline))) })
    }

    @Test fun failedEncodingLeavesPreviousEntryIntact() = runBlocking {
        store.save(listOf(day), key, instant)
        failure<SerializationException> {
            store.save(listOf(day.copy(temperatureMax = Double.NaN)), key, instant.plusSeconds(1))
        }
        assertEquals(CachedForecast(listOf(day), instant), store.load(key))
    }

    @Test fun newRepositoryAndStoreCanLoadSavedNetworkResultOffline() = runBlocking {
        assertEquals(listOf(day), fetch(repository(successfulService)))
        val anotherStore = ForecastCacheStore { database.cachedForecastDao() }
        val nextRepository = RemoteWeatherRepository(failingService(IOException("offline")), anotherStore, now = { instant })
        assertEquals(listOf(day), fetch(nextRepository))
    }

    @Test fun refreshFailureNeverFallsBackToRoomOrChangesSavedForecast() = runBlocking {
        store.save(listOf(day), key, instant)
        val offline = IOException("offline")
        assertSame(offline, failure<IOException> {
            fetch(repository(failingService(offline)), ForecastLoadPolicy.REFRESH)
        })
        assertEquals(CachedForecast(listOf(day), instant), store.load(key))
    }

    @Test fun realStoredTimestampAcceptsSixHoursAndRejectsOlderOrFutureEntries() = runBlocking {
        val offline = IOException("offline")
        val repository = repository(failingService(offline))
        store.save(listOf(day), key, instant.minusSeconds(6 * 3600))
        assertEquals(listOf(day), fetch(repository))
        for (date in listOf(instant.minusSeconds(6 * 3600).minusMillis(1), instant.plusMillis(1))) {
            store.save(listOf(day), key, date)
            assertSame(offline, failure<IOException> { fetch(repository) })
        }
    }

    @Test fun closingRoomCancelsItsQueryScopeAndCancellationPropagates() = runBlocking {
        store.save(listOf(day), key, instant)
        database.close()
        // Room closes its coroutine scope, so this is cancellation, not an ordinary IO error.
        failure<CancellationException> { fetch(repository(successfulService)) }
        failure<CancellationException> { fetch(repository(failingService(IOException("offline")))) }
        Unit
    }

    @Test fun roomOpenFailureIsDeferredAndDoesNotHideValidNetworkResults() = runBlocking {
        var opens = 0
        val broken = Room.inMemoryDatabaseBuilder(context, ForecastDatabase::class.java)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) { opens++; throw SQLiteException("unavailable storage") }
            }).build()
        try {
            val cache = ForecastCacheStore { broken.cachedForecastDao() }
            val repository = RemoteWeatherRepository(successfulService, cache, now = { instant })
            assertEquals(0, opens)
            assertEquals(listOf(day), fetch(repository))
            assertTrue(opens > 0)
        } finally { broken.close() }
    }

    @Test fun concurrentSavesKeepOneCompleteRowPerKey() = runBlocking {
        coroutineScope {
            (1..12).map { index ->
                async { store.save(listOf(day.copy(temperatureMax = index.toDouble())), key, instant.plusSeconds(index.toLong())) }
            }.awaitAll()
        }
        val saved = checkNotNull(store.load(key))
        val value = checkNotNull(saved.days.single().temperatureMax).toInt()
        assertTrue(value in 1..12)
        assertEquals(instant.plusSeconds(value.toLong()), saved.fetchedAt)
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM cached_forecasts").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
    }

    @Test fun fileDatabaseSurvivesCloseAndReopen() = runBlocking {
        val name = "forecast-cache-test-${UUID.randomUUID()}.db"
        fun open() = Room.databaseBuilder(context, ForecastDatabase::class.java, name).build()
        try {
            val first = open()
            try { ForecastCacheStore { first.cachedForecastDao() }.save(listOf(day), key, instant) }
            finally { first.close() }
            val second = open()
            try {
                assertEquals(CachedForecast(listOf(day), instant), ForecastCacheStore { second.cachedForecastDao() }.load(key))
            } finally { second.close() }
        } finally { context.deleteDatabase(name) }
        Unit
    }

    private fun repository(service: ForecastService) = RemoteWeatherRepository(service, store, now = { instant })
    private suspend fun fetch(repository: RemoteWeatherRepository, policy: ForecastLoadPolicy = ForecastLoadPolicy.REGULAR) =
        repository.getForecast(51.5, -0.12, "Europe/London", policy)

    private val successfulService = object : ForecastService {
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?) = ForecastResponseDto(
            DailyForecastDto(listOf("2026-11-15"), listOf(12.5), listOf(6.2), listOf(3.0),
                listOf(60), listOf(0.0), listOf(18.0), listOf(61)),
        )
    }

    private fun failingService(error: IOException) = object : ForecastService {
        override suspend fun getForecast(latitude: Double, longitude: Double, timeZoneId: String?) = throw error
    }

    private suspend inline fun <reified T : Exception> failure(block: () -> Unit): T {
        try { block() } catch (error: Exception) {
            if (error is T) return error
            throw AssertionError("Expected ${T::class.java.simpleName}, got $error", error)
        }
        throw AssertionError("Expected ${T::class.java.simpleName}")
    }
}
