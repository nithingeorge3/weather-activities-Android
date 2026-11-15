package com.example.weatheractivities.networking

import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.fixture
import com.example.weatheractivities.forecastDto
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

class ForecastServiceTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var service: ForecastService
    private val latestCall = AtomicReference<Call>()

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS)
            .eventListener(object : EventListener() {
                override fun callStart(call: Call) { latestCall.set(call) }
            }).build()
        service = OpenMeteoServices(
            client, server.url("/").toString(), server.url("/").toString(),
        ).forecastService
    }

    @After
    fun tearDown() {
        client.dispatcher.executorService.shutdownNow()
        client.connectionPool.evictAll()
        server.shutdown()
    }

    @Test(timeout = 10000)
    fun decodesAllFieldsFromIosForecastFixture() = runBlocking {
        respond(fixture("ForecastSuccess.json"))
        assertEquals(forecastDto(), fetch())
    }

    @Test(timeout = 10000)
    fun nullableMeasurementsArePreserved() = runBlocking {
        respond("""{"daily":{
            "time":["2026-11-15"],"temperature_2m_max":[null],"temperature_2m_min":[null],
            "precipitation_sum":[null],"precipitation_probability_max":[null],
            "snowfall_sum":[null],"wind_speed_10m_max":[null],"weather_code":[null]
        }}""")
        val daily = fetch().daily
        assertEquals(listOf("2026-11-15"), daily.time)
        assertEquals(listOf(null), daily.temperatureMax)
        assertEquals(listOf(null), daily.temperatureMin)
        assertEquals(listOf(null), daily.precipitationSum)
        assertEquals(listOf(null), daily.precipitationProbabilityMax)
        assertEquals(listOf(null), daily.snowfallSum)
        assertEquals(listOf(null), daily.windSpeedMax)
        assertEquals(listOf(null), daily.weatherCode)
    }

    @Test(timeout = 10000)
    fun sendsExactForecastParameters() = runBlocking {
        respond(fixture("ForecastSuccess.json"))
        fetch()
        val request = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        val url = checkNotNull(request.requestUrl)
        assertEquals("GET", request.method)
        assertEquals("/v1/forecast", url.encodedPath)
        assertEquals(setOf("latitude", "longitude", "daily", "timezone", "forecast_days"), url.queryParameterNames)
        assertEquals("51.5", url.queryParameter("latitude"))
        assertEquals("-0.12", url.queryParameter("longitude"))
        assertEquals("7", url.queryParameter("forecast_days"))
        assertEquals("Europe/London", url.queryParameter("timezone"))
        assertEquals(
            "temperature_2m_max,temperature_2m_min,precipitation_sum," +
                "precipitation_probability_max,snowfall_sum,wind_speed_10m_max,weather_code",
            url.queryParameter("daily"),
        )
    }

    @Test(timeout = 10000)
    fun absentTimezoneUsesAuto() = runBlocking {
        respond(fixture("ForecastSuccess.json"))
        fetch(timeZoneId = null)
        assertEquals("auto", checkNotNull(server.takeRequest(1, TimeUnit.SECONDS)).requestUrl?.queryParameter("timezone"))
    }

    @Test(timeout = 10000)
    fun emptyTimezoneIsForwardedLikeIosInsteadOfTreatedAsAbsent() = runBlocking {
        respond(fixture("ForecastSuccess.json"))
        fetch(timeZoneId = "")
        assertEquals("", checkNotNull(server.takeRequest(1, TimeUnit.SECONDS)).requestUrl?.queryParameter("timezone"))
    }

    @Test(timeout = 10000)
    fun unknownMetadataDoesNotBreakDecoding() = runBlocking {
        respond(fixture("ForecastSuccess.json").replaceFirst("{", """{"latitude":51.5,"timezone":"Europe/London","""))
        assertEquals(forecastDto(), fetch())
    }

    @Test(timeout = 10000)
    fun malformedJsonFails() = runBlocking {
        respond("invalid JSON")
        expectFailure<SerializationException> { fetch() }
        Unit
    }

    @Test(timeout = 10000)
    fun missingOrNullDailyAndWrongRootTypeFail() = runBlocking {
        for (json in listOf("{}", "null", "[]", """{"daily":null}""")) {
            respond(json)
            expectFailure<SerializationException> { fetch() }
        }
    }

    @Test(timeout = 10000)
    fun everyDailyArrayIsRequired() = runBlocking {
        val daily = Json.parseToJsonElement(fixture("ForecastSuccess.json")).jsonObject.getValue("daily").jsonObject
        for (key in daily.keys) {
            respond(JsonObject(mapOf("daily" to JsonObject(daily - key))).toString())
            expectFailure<SerializationException> { fetch() }
        }
    }

    @Test(timeout = 10000)
    fun nullArrayAndNullDateAreInvalid() = runBlocking {
        for (json in listOf(
            fixture("ForecastSuccess.json").replace(Regex("\"wind_speed_10m_max\"\\s*:\\s*\\[[^]]*]"), "\"wind_speed_10m_max\":null"),
            fixture("ForecastSuccess.json").replace("\"2026-11-15\"", "null"),
        )) {
            respond(json)
            expectFailure<SerializationException> { fetch() }
        }
    }

    @Test(timeout = 10000)
    fun wrongNumericTypeFailsInsteadOfCoercingToMissing() = runBlocking {
        respond(fixture("ForecastSuccess.json").replace("12.5", "\"hot\""))
        expectFailure<SerializationException> { fetch() }
        Unit
    }

    @Test(timeout = 10000)
    fun validEmptyArraysDecodeSuccessfully() = runBlocking {
        respond(fixture("ForecastSuccess.json").replace(Regex("\\[[^]]*]"), "[]"))
        val daily = fetch().daily
        assertEquals(emptyList<Any>(), daily.time)
        assertEquals(emptyList<Any>(), daily.temperatureMax)
        assertEquals(emptyList<Any>(), daily.weatherCode)
    }

    @Test(timeout = 10000)
    fun httpFailurePreservesStatus() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("unavailable"))
        assertEquals(503, expectFailure<HttpException> { fetch() }.code())
    }

    @Test(timeout = 10000)
    fun noContentResponseFailsClearly() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        expectFailure<InvalidResponseException> { fetch() }
        Unit
    }

    @Test(timeout = 10000)
    fun emptyBodyIsNotAnEmptyForecast() = runBlocking {
        respond("")
        expectFailure<SerializationException> { fetch() }
        Unit
    }

    @Test(timeout = 10000)
    fun cancellationCancelsTheUnderlyingHttpCall() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val pending = async { fetch() }
        withContext(Dispatchers.IO) {
            checkNotNull(server.takeRequest(2, TimeUnit.SECONDS)) { "Request did not reach local server" }
        }
        pending.cancelAndJoin()
        assertTrue(pending.isCancelled)
        assertTrue(latestCall.get().isCanceled())
    }

    private suspend fun fetch(timeZoneId: String? = "Europe/London") =
        service.getForecast(51.5, -0.12, timeZoneId)

    private fun respond(json: String) {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(json))
    }
}
