package com.example.weatheractivities.domain.usecase

import com.example.weatheractivities.domain.model.ActivityRecommendation
import com.example.weatheractivities.domain.model.ActivityType
import com.example.weatheractivities.domain.model.ActivityType.INDOOR_SIGHTSEEING
import com.example.weatheractivities.domain.model.ActivityType.OUTDOOR_SIGHTSEEING
import com.example.weatheractivities.domain.model.ActivityType.SKIING
import com.example.weatheractivities.domain.model.ActivityType.SURFING
import com.example.weatheractivities.domain.model.ForecastDay
import com.example.weatheractivities.domain.model.ForecastLoadPolicy
import com.example.weatheractivities.domain.repository.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GetActivityRecommendationsUseCaseTest {
    // Inputs from the iOS GetActivityRecommendationsUseCaseTests.makeDay helper.
    // Expected scores below are literal, independently calculated values, not a second scorer.
    @Test
    fun snowyIosFixtureFavoursSkiing() = runTest {
        val actual = recommendations(makeDay(temperature = -2.0, snowfall = 10.0))

        assertEquals(
            listOf(
                expected(SKIING, 100, SNOW),
                expected(SURFING, 75, SURF_WEATHER),
                expected(OUTDOOR_SIGHTSEEING, 70, OUTDOOR_TEMPERATURE),
                expected(INDOOR_SIGHTSEEING, 65, INDOOR_ALTERNATIVE),
            ),
            actual,
        )
    }

    @Test
    fun rainyIosFixtureFavoursIndoorSightseeing() = runTest {
        val actual = recommendations(
            makeDay(temperature = 12.0, precipitation = 15.0, rainProbability = 95),
        )

        assertEquals(
            listOf(
                expected(INDOOR_SIGHTSEEING, 75, INDOOR_RAIN),
                expected(OUTDOOR_SIGHTSEEING, 65, OUTDOOR_RAIN),
                expected(SURFING, 60, SURF_WEATHER),
                expected(SKIING, 20, LITTLE_SNOW),
            ),
            actual,
        )
    }

    @Test
    fun clearIosFixtureFavoursOutdoorSightseeing() = runTest {
        assertEquals(
            listOf(
                expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD),
                expected(SURFING, 70, SURF_WEATHER),
                expected(INDOOR_SIGHTSEEING, 50, INDOOR_ALTERNATIVE),
                expected(SKIING, 20, LITTLE_SNOW),
            ),
            recommendations(makeDay(wind = 8.0)),
        )
    }

    @Test
    fun defaultIosFixtureOrdersByScoreThenRawValue() = runTest {
        assertEquals(expectedDefaultRecommendations(), recommendations(makeDay()))
    }

    @Test
    fun forecastSuccessJsonValuesMatchIosScoring() = runTest {
        // Transcribed from iOS WeatherActivitiesTests/ActivityRecommendations/ForecastSuccess.json.
        // Domain tests use the decoded values directly; JSON decoding belongs to Phase 3.
        val forecast = ForecastDay(
            date = "2026-11-15",
            temperatureMax = 12.5,
            temperatureMin = 6.2,
            precipitationSum = 3.0,
            precipitationProbabilityMax = 60,
            snowfallSum = 0.0,
            windSpeedMax = 18.0,
            weatherCode = 61,
        )
        assertEquals(
            listOf(
                expected(OUTDOOR_SIGHTSEEING, 85, OUTDOOR_GOOD),
                expected(SURFING, 85, SURF_WEATHER),
                expected(INDOOR_SIGHTSEEING, 65, INDOOR_RAIN),
                expected(SKIING, 20, LITTLE_SNOW),
            ),
            recommendations(forecast),
        )
    }

    @Test
    fun skiingSnowBoundaries() = runTest {
        // With T=20 and W=10, only the 15 wind points accompany snow points.
        assertScores(
            SKIING,
            makeDay(snowfall = -0.01) to 20,
            makeDay(snowfall = 0.0) to 20,
            makeDay(snowfall = 0.01) to 50,
            makeDay(snowfall = 4.99) to 50,
            makeDay(snowfall = 5.0) to 80,
            makeDay(snowfall = 5.01) to 80,
        )
    }

    @Test
    fun skiingTemperatureBoundaries() = runTest {
        assertScores(
            SKIING,
            makeDay(temperature = 1.99) to 40,
            makeDay(temperature = 2.0) to 40,
            makeDay(temperature = 2.01) to 30,
            makeDay(temperature = 5.99) to 30,
            makeDay(temperature = 6.0) to 30,
            makeDay(temperature = 6.01) to 20,
        )
    }

    @Test
    fun skiingWindBoundaries() = runTest {
        assertScores(
            SKIING,
            makeDay(wind = 24.99) to 20,
            makeDay(wind = 25.0) to 20,
            makeDay(wind = 25.01) to 10,
            makeDay(wind = 39.99) to 10,
            makeDay(wind = 40.0) to 10,
            makeDay(wind = 40.01) to 5,
        )
    }

    @Test
    fun surfingWindBoundaries() = runTest {
        assertScores(
            SURFING,
            makeDay(wind = 9.99) to 70,
            makeDay(wind = 10.0) to 100,
            makeDay(wind = 10.01) to 100,
            makeDay(wind = 29.99) to 100,
            makeDay(wind = 30.0) to 100,
            makeDay(wind = 30.01) to 70,
            makeDay(wind = 44.99) to 70,
            makeDay(wind = 45.0) to 50,
            makeDay(wind = 45.01) to 50,
        )
    }

    @Test
    fun surfingTemperatureBoundaries() = runTest {
        assertScores(
            SURFING,
            makeDay(temperature = 7.99) to 75,
            makeDay(temperature = 8.0) to 85,
            makeDay(temperature = 8.01) to 85,
            makeDay(temperature = 14.99) to 85,
            makeDay(temperature = 15.0) to 100,
            makeDay(temperature = 15.01) to 100,
        )
    }

    @Test
    fun surfingPrecipitationBoundary() = runTest {
        assertScores(
            SURFING,
            makeDay(precipitation = 4.99) to 100,
            makeDay(precipitation = 5.0) to 75,
            makeDay(precipitation = 5.01) to 75,
        )
    }

    @Test
    fun outdoorTemperatureBoundaries() = runTest {
        assertScores(
            OUTDOOR_SIGHTSEEING,
            makeDay(temperature = 4.99) to 70,
            makeDay(temperature = 5.0) to 85,
            makeDay(temperature = 5.01) to 85,
            makeDay(temperature = 9.99) to 85,
            makeDay(temperature = 10.0) to 100,
            makeDay(temperature = 10.01) to 100,
            makeDay(temperature = 24.99) to 100,
            makeDay(temperature = 25.0) to 100,
            makeDay(temperature = 25.01) to 85,
            makeDay(temperature = 29.99) to 85,
            makeDay(temperature = 30.0) to 85,
            makeDay(temperature = 30.01) to 70,
        )
    }

    @Test
    fun outdoorPrecipitationBoundaries() = runTest {
        assertScores(
            OUTDOOR_SIGHTSEEING,
            makeDay(precipitation = 0.99) to 100,
            makeDay(precipitation = 1.0) to 85,
            makeDay(precipitation = 1.01) to 85,
            makeDay(precipitation = 4.99) to 85,
            makeDay(precipitation = 5.0) to 75,
            makeDay(precipitation = 5.01) to 75,
        )
    }

    @Test
    fun outdoorWindBoundaries() = runTest {
        assertScores(
            OUTDOOR_SIGHTSEEING,
            makeDay(wind = 19.99) to 100,
            makeDay(wind = 20.0) to 95,
            makeDay(wind = 20.01) to 95,
            makeDay(wind = 39.99) to 95,
            makeDay(wind = 40.0) to 90,
            makeDay(wind = 40.01) to 90,
        )
    }

    @Test
    fun outdoorRainProbabilityBoundary() = runTest {
        assertScores(
            OUTDOOR_SIGHTSEEING,
            makeDay(rainProbability = 69) to 100,
            makeDay(rainProbability = 70) to 90,
            makeDay(rainProbability = 71) to 90,
        )
    }

    @Test
    fun indoorPrecipitationBoundaries() = runTest {
        assertScores(
            INDOOR_SIGHTSEEING,
            makeDay(precipitation = 2.99) to 50,
            makeDay(precipitation = 3.0) to 65,
            makeDay(precipitation = 3.01) to 65,
            makeDay(precipitation = 9.99) to 65,
            makeDay(precipitation = 10.0) to 75,
            makeDay(precipitation = 10.01) to 75,
        )
    }

    @Test
    fun indoorWindBoundary() = runTest {
        assertScores(
            INDOOR_SIGHTSEEING,
            makeDay(wind = 34.99) to 50,
            makeDay(wind = 35.0) to 65,
            makeDay(wind = 35.01) to 65,
        )
    }

    @Test
    fun indoorTemperatureBoundaries() = runTest {
        assertScores(
            INDOOR_SIGHTSEEING,
            makeDay(temperature = 4.99) to 65,
            makeDay(temperature = 5.0) to 50,
            makeDay(temperature = 5.01) to 50,
            makeDay(temperature = 29.99) to 50,
            makeDay(temperature = 30.0) to 50,
            makeDay(temperature = 30.01) to 65,
        )
    }

    @Test
    fun stormCodeRangeIncludes95Through99Only() = runTest {
        for (code in listOf(94, 100)) {
            assertEquals(expectedDefaultRecommendations(), recommendations(makeDay(weatherCode = code)))
        }
        for (code in listOf(95, 96, 97, 98, 99)) {
            assertEquals(
                listOf(
                    expected(INDOOR_SIGHTSEEING, 65, INDOOR_ALTERNATIVE),
                    expected(OUTDOOR_SIGHTSEEING, 65, OUTDOOR_GOOD),
                    expected(SURFING, 40, SURF_STORM),
                    expected(SKIING, 0, LITTLE_SNOW),
                ),
                recommendations(makeDay(weatherCode = code)),
            )
        }
    }

    @Test
    fun stormPenaltiesApplyWithoutClampingAwayTheirWeights() = runTest {
        assertEquals(
            listOf(
                expected(INDOOR_SIGHTSEEING, 65, INDOOR_ALTERNATIVE),
                expected(OUTDOOR_SIGHTSEEING, 65, OUTDOOR_GOOD),
                expected(SKIING, 60, SNOW),
                expected(SURFING, 40, SURF_STORM),
            ),
            recommendations(makeDay(snowfall = 5.0, weatherCode = 95)),
        )
    }

    @Test
    fun scoresClampAtZeroAndOneHundred() = runTest {
        // Unclamped: indoor 120, outdoor -10, skiing -15, surfing -35.
        assertEquals(
            listOf(
                expected(INDOOR_SIGHTSEEING, 100, INDOOR_RAIN),
                expected(OUTDOOR_SIGHTSEEING, 0, OUTDOOR_RAIN),
                expected(SKIING, 0, LITTLE_SNOW),
                expected(SURFING, 0, SURF_STORM),
            ),
            recommendations(makeDay(
                temperature = 40.0, precipitation = 10.0, rainProbability = 100,
                wind = 50.0, weatherCode = 95,
            )),
        )
    }

    @Test
    fun emptyForecastReturnsNoRecommendations() = runTest {
        assertEquals(emptyList<ActivityRecommendation>(), recommendations())
    }

    @Test
    fun allMissingWeatherReturnsFourZeroScoresWithoutDates() = runTest {
        assertEquals(expectedMissingRecommendations(), recommendations(ForecastDay(FIXTURE_DATE)))
    }

    @Test
    fun missingMaximumTemperatureInvalidatesEveryActivityEvenWithMinimumTemperature() = runTest {
        assertEquals(
            expectedMissingRecommendations(),
            recommendations(makeDay().copy(temperatureMax = null)),
        )
    }

    @Test
    fun missingWindInvalidatesEveryActivity() = runTest {
        assertEquals(
            expectedMissingRecommendations(),
            recommendations(makeDay().copy(windSpeedMax = null)),
        )
    }

    @Test
    fun missingSnowOnlyInvalidatesSkiing() = runTest {
        assertEquals(
            listOf(
                expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD),
                expected(SURFING, 100, SURF_WEATHER),
                expected(INDOOR_SIGHTSEEING, 50, INDOOR_ALTERNATIVE),
                expected(SKIING, 0, NO_DATA, bestDay = ""),
            ),
            recommendations(makeDay().copy(snowfallSum = null)),
        )
    }

    @Test
    fun missingPrecipitationStillAllowsSkiing() = runTest {
        assertEquals(
            listOf(
                expected(SKIING, 20, LITTLE_SNOW),
                expected(INDOOR_SIGHTSEEING, 0, NO_DATA, bestDay = ""),
                expected(OUTDOOR_SIGHTSEEING, 0, NO_DATA, bestDay = ""),
                expected(SURFING, 0, NO_DATA, bestDay = ""),
            ),
            recommendations(makeDay().copy(precipitationSum = null)),
        )
    }

    @Test
    fun optionalWeatherValuesDoNotExcludeADay() = runTest {
        assertEquals(
            expectedDefaultRecommendations(),
            recommendations(makeDay().copy(
                temperatureMin = null, precipitationProbabilityMax = null, weatherCode = null,
            )),
        )
    }

    @Test
    fun minimumTemperatureDoesNotAffectScoring() = runTest {
        assertEquals(
            expectedDefaultRecommendations(),
            recommendations(makeDay().copy(temperatureMin = -100.0)),
        )
    }

    @Test
    fun activitiesSelectFromTheirOwnEligibleDays() = runTest {
        val snowDay = makeDay(date = "2026-11-17", temperature = -2.0, snowfall = 10.0)
            .copy(precipitationSum = null)
        val clearDay = makeDay(date = "2026-11-18", wind = 8.0).copy(snowfallSum = null)

        assertEquals(
            listOf(
                expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD, "2026-11-18"),
                expected(SKIING, 100, SNOW, "2026-11-17"),
                expected(SURFING, 70, SURF_WEATHER, "2026-11-18"),
                expected(INDOOR_SIGHTSEEING, 50, INDOOR_ALTERNATIVE, "2026-11-18"),
            ),
            recommendations(snowDay, clearDay),
        )
    }

    @Test
    fun validZeroScoreRetainsDateAndExplanationInsteadOfUsingMissingDay() = runTest {
        val actual = recommendations(
            ForecastDay("2026-11-01"),
            makeDay(wind = 50.0, weatherCode = 95),
        ).single { it.activity == SKIING }

        assertEquals(expected(SKIING, 0, LITTLE_SNOW), actual)
    }

    @Test
    fun higherScoreBeatsEarlierDateAndUsesWinningDaysExplanation() = runTest {
        val storm = makeDay(
            date = "2026-11-14", temperature = 40.0, precipitation = 10.0,
            rainProbability = 100, wind = 50.0, weatherCode = 95,
        )
        assertEquals(
            listOf(
                expected(INDOOR_SIGHTSEEING, 100, INDOOR_RAIN, "2026-11-14"),
                expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD),
                expected(SURFING, 100, SURF_WEATHER),
                expected(SKIING, 20, LITTLE_SNOW),
            ),
            recommendations(storm, makeDay()),
        )
    }

    @Test
    fun equalScoresChooseEarliestDateRegardlessOfInputOrder() = runTest {
        assertEquals(
            expectedDefaultRecommendations(),
            recommendations(
                makeDay(date = "2026-11-17"), makeDay(), makeDay(date = "2026-11-16"),
            ),
        )
    }

    @Test
    fun equalScoresAndDatesPreserveFirstInputForExplanation() = runTest {
        val littleSnow = makeDay(snowfall = 0.5)
        val snow = makeDay(snowfall = 1.0)
        assertEquals(
            expected(SKIING, 50, LITTLE_SNOW),
            recommendations(littleSnow, snow).single { it.activity == SKIING },
        )
        assertEquals(
            expected(SKIING, 50, SNOW),
            recommendations(snow, littleSnow).single { it.activity == SKIING },
        )
    }

    @Test
    fun fourEqualPositiveScoresUseSwiftRawValueOrder() = runTest {
        assertEquals(
            listOf(
                expected(INDOOR_SIGHTSEEING, 100, INDOOR_RAIN, "2026-11-17"),
                expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD),
                expected(SKIING, 100, SNOW, "2026-11-16"),
                expected(SURFING, 100, SURF_WEATHER),
            ),
            recommendations(
                makeDay(),
                makeDay(date = "2026-11-16", temperature = 0.0, snowfall = 5.0),
                makeDay(
                    date = "2026-11-17", temperature = 40.0, precipitation = 10.0,
                    wind = 50.0, weatherCode = 95,
                ),
            ),
        )
    }

    @Test
    fun seventhDayIsIncluded() = runTest {
        val days = List(6) { ForecastDay("2026-11-14") } + makeDay()
        assertEquals(expectedDefaultRecommendations(), recommendations(*days.toTypedArray()))
    }

    @Test
    fun eighthDayIsIgnoredEvenWithEarlierDateAndHigherScores() = runTest {
        val days = listOf(20, 19, 18, 17, 16, 15, 14).map {
            makeDay(date = "2026-11-$it", wind = 8.0)
        } + makeDay(date = "2026-11-01", temperature = 0.0, snowfall = 5.0)

        assertEquals(
            listOf(
                expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD, "2026-11-14"),
                expected(SURFING, 70, SURF_WEATHER, "2026-11-14"),
                expected(INDOOR_SIGHTSEEING, 50, INDOOR_ALTERNATIVE, "2026-11-14"),
                expected(SKIING, 20, LITTLE_SNOW, "2026-11-14"),
            ),
            recommendations(*days.toTypedArray()),
        )
    }

    @Test
    fun missingFirstSevenDaysDoNotAllowAnEighthValidDay() = runTest {
        val days = List(7) { ForecastDay("2026-11-14") } + makeDay()
        assertEquals(expectedMissingRecommendations(), recommendations(*days.toTypedArray()))
    }

    @Test
    fun forwardsRegularRequestIncludingNullTimezone() = runTest {
        val repository = FakeWeatherRepository()
        GetActivityRecommendationsUseCase(repository).execute(
            latitude = 35.0, longitude = 139.0, timeZoneId = null,
            policy = ForecastLoadPolicy.REGULAR,
        )
        assertEquals(
            listOf(Request(35.0, 139.0, null, ForecastLoadPolicy.REGULAR)),
            repository.requests,
        )
    }

    @Test
    fun forwardsRefreshPolicyWithoutChangingInputs() = runTest {
        val repository = FakeWeatherRepository()
        GetActivityRecommendationsUseCase(repository).execute(
            latitude = 51.5085, longitude = -0.1257, timeZoneId = "Europe/London",
            policy = ForecastLoadPolicy.REFRESH,
        )
        assertEquals(
            listOf(Request(51.5085, -0.1257, "Europe/London", ForecastLoadPolicy.REFRESH)),
            repository.requests,
        )
    }

    @Test
    fun repositoryFailurePropagatesUnchanged() = runTest {
        val error = IllegalStateException("Forecast unavailable")
        val repository = FakeWeatherRepository(failure = error)
        try {
            execute(repository)
            fail("Expected the repository failure")
        } catch (actual: IllegalStateException) {
            assertSame(error, actual)
        }
        assertEquals(1, repository.requests.size)
    }

    @Test
    fun repositoryCancellationPropagatesUnchanged() = runTest {
        val cancellation = CancellationException("Cancelled forecast")
        val repository = FakeWeatherRepository(failure = cancellation)
        try {
            execute(repository)
            fail("Expected cancellation")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
    }

    @Test
    fun cancellationIsCheckedAfterRepositoryReturns() = runTest {
        val repository = FakeWeatherRepository(
            days = listOf(makeDay()),
            onGetForecast = { currentCoroutineContext().cancel() },
        )
        var returnedRecommendations = false
        val job = launch {
            execute(repository)
            returnedRecommendations = true
        }
        job.join()

        assertTrue(job.isCancelled)
        assertFalse(returnedRecommendations)
    }

    @Test
    fun skiingExplanationChangesAtOneCentimetreOfSnow() = runTest {
        assertExplanation(SKIING, makeDay(snowfall = 0.99), LITTLE_SNOW)
        assertExplanation(SKIING, makeDay(snowfall = 1.0), SNOW)
        assertExplanation(SKIING, makeDay(snowfall = 1.01), SNOW)
    }

    @Test
    fun outdoorRainExplanationTakesPriorityOverWindAndTemperature() = runTest {
        assertExplanation(
            OUTDOOR_SIGHTSEEING,
            makeDay(precipitation = 5.0, wind = 40.0, temperature = 40.0),
            OUTDOOR_RAIN,
        )
    }

    @Test
    fun outdoorWindExplanationTakesPriorityOverTemperature() = runTest {
        assertExplanation(
            OUTDOOR_SIGHTSEEING,
            makeDay(precipitation = 4.99, wind = 40.0, temperature = 40.0),
            OUTDOOR_WIND,
        )
        assertExplanation(
            OUTDOOR_SIGHTSEEING,
            makeDay(precipitation = 4.99, wind = 39.99, temperature = 40.0),
            OUTDOOR_TEMPERATURE,
        )
    }

    @Test
    fun outdoorTemperatureExplanationUsesStrictBoundaries() = runTest {
        assertExplanation(OUTDOOR_SIGHTSEEING, makeDay(temperature = 4.99), OUTDOOR_TEMPERATURE)
        assertExplanation(OUTDOOR_SIGHTSEEING, makeDay(temperature = 5.0), OUTDOOR_GOOD)
        assertExplanation(OUTDOOR_SIGHTSEEING, makeDay(temperature = 30.0), OUTDOOR_GOOD)
        assertExplanation(OUTDOOR_SIGHTSEEING, makeDay(temperature = 30.01), OUTDOOR_TEMPERATURE)
    }

    @Test
    fun indoorExplanationPrioritizesRainThenWindThenAlternative() = runTest {
        assertExplanation(
            INDOOR_SIGHTSEEING,
            makeDay(precipitation = 3.0, wind = 35.0, temperature = 40.0), INDOOR_RAIN,
        )
        assertExplanation(
            INDOOR_SIGHTSEEING,
            makeDay(precipitation = 2.99, wind = 35.0, temperature = 40.0), INDOOR_WIND,
        )
        assertExplanation(
            INDOOR_SIGHTSEEING,
            makeDay(precipitation = 2.99, wind = 34.99, temperature = 40.0), INDOOR_ALTERNATIVE,
        )
    }

    private suspend fun recommendations(vararg days: ForecastDay): List<ActivityRecommendation> =
        execute(FakeWeatherRepository(days.toList()))

    private suspend fun execute(repository: WeatherRepository): List<ActivityRecommendation> =
        GetActivityRecommendationsUseCase(repository).execute(
            latitude = 51.5085,
            longitude = -0.1257,
            timeZoneId = "Europe/London",
            policy = ForecastLoadPolicy.REGULAR,
        )

    private suspend fun assertScores(activity: ActivityType, vararg cases: Pair<ForecastDay, Int>) {
        for ((day, expectedScore) in cases) {
            val actual = recommendations(day).single { it.activity == activity }
            assertEquals("$activity: $day", expectedScore, actual.score)
        }
    }

    private suspend fun assertExplanation(activity: ActivityType, day: ForecastDay, expected: String) {
        val actual = recommendations(day).single { it.activity == activity }
        assertEquals("$activity: $day", expected, actual.explanation)
    }

    private fun expected(
        activity: ActivityType,
        score: Int,
        explanation: String,
        bestDay: String = FIXTURE_DATE,
    ) = ActivityRecommendation(activity, score, bestDay, explanation)

    private fun expectedDefaultRecommendations() = listOf(
        expected(OUTDOOR_SIGHTSEEING, 100, OUTDOOR_GOOD),
        expected(SURFING, 100, SURF_WEATHER),
        expected(INDOOR_SIGHTSEEING, 50, INDOOR_ALTERNATIVE),
        expected(SKIING, 20, LITTLE_SNOW),
    )

    private fun expectedMissingRecommendations() = listOf(
        expected(INDOOR_SIGHTSEEING, 0, NO_DATA, bestDay = ""),
        expected(OUTDOOR_SIGHTSEEING, 0, NO_DATA, bestDay = ""),
        expected(SKIING, 0, NO_DATA, bestDay = ""),
        expected(SURFING, 0, NO_DATA, bestDay = ""),
    )

    private fun makeDay(
        date: String = FIXTURE_DATE,
        temperature: Double = 20.0,
        precipitation: Double = 0.0,
        rainProbability: Int = 0,
        snowfall: Double = 0.0,
        wind: Double = 10.0,
        weatherCode: Int = 0,
    ) = ForecastDay(
        date = date,
        temperatureMax = temperature,
        temperatureMin = temperature - 5,
        precipitationSum = precipitation,
        precipitationProbabilityMax = rainProbability,
        snowfallSum = snowfall,
        windSpeedMax = wind,
        weatherCode = weatherCode,
    )

    private data class Request(
        val latitude: Double,
        val longitude: Double,
        val timeZoneId: String?,
        val policy: ForecastLoadPolicy,
    )

    private class FakeWeatherRepository(
        private val days: List<ForecastDay> = emptyList(),
        private val failure: Exception? = null,
        private val onGetForecast: suspend () -> Unit = {},
    ) : WeatherRepository {
        val requests = mutableListOf<Request>()

        override suspend fun getForecast(
            latitude: Double,
            longitude: Double,
            timeZoneId: String?,
            policy: ForecastLoadPolicy,
        ): List<ForecastDay> {
            requests += Request(latitude, longitude, timeZoneId, policy)
            failure?.let { throw it }
            onGetForecast()
            return days
        }
    }

    private companion object {
        const val FIXTURE_DATE = "2026-11-15"
        const val NO_DATA = "Not enough weather data available."
        const val LITTLE_SNOW = "Little new snow expected. Check resort conditions."
        const val SNOW = "Snow is forecast. Check local ski conditions."
        const val SURF_WEATHER = "Weather-only estimate. Wave conditions are unknown."
        const val SURF_STORM = "Stormy weather expected. Wave conditions are unknown."
        const val OUTDOOR_GOOD = "Good weather for outdoor sightseeing."
        const val OUTDOOR_RAIN = "Rain may affect outdoor activities."
        const val OUTDOOR_WIND = "Strong winds may affect outdoor activities."
        const val OUTDOOR_TEMPERATURE = "Temperatures may be uncomfortable outdoors."
        const val INDOOR_RAIN = "Rain makes indoor activities a good choice."
        const val INDOOR_WIND = "Windy weather favours indoor activities."
        const val INDOOR_ALTERNATIVE = "A good alternative to outdoor activities."
    }
}
