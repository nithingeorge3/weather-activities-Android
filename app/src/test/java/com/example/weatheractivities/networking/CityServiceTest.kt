package com.example.weatheractivities.networking

import com.example.weatheractivities.expectFailure
import com.example.weatheractivities.fixture
import com.example.weatheractivities.londonDto
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

class CityServiceTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var service: CityService

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false).build()
        service = OpenMeteoServices(
            client, server.url("/").toString(), server.url("/").toString(),
        ).cityService
    }

    @After
    fun tearDown() {
        client.dispatcher.executorService.shutdownNow()
        client.connectionPool.evictAll()
        server.shutdown()
    }

    @Test(timeout = 10000)
    fun decodesIosCityFixture() = runBlocking {
        respond(fixture("CitySearchSuccess.json"))
        assertEquals(listOf(londonDto()), service.searchCities("London"))
    }

    @Test(timeout = 10000)
    fun emptyResultsReturnEmptyList() = runBlocking {
        respond(fixture("CitySearchEmpty.json"))
        assertEquals(emptyList<Any>(), service.searchCities("Unknown"))
    }

    @Test(timeout = 10000)
    fun missingResultsReturnEmptyList() = runBlocking {
        respond("{}")
        assertEquals(emptyList<Any>(), service.searchCities("Unknown"))
    }

    @Test(timeout = 10000)
    fun nullResultsReturnEmptyList() = runBlocking {
        respond("""{"results":null}""")
        assertEquals(emptyList<Any>(), service.searchCities("Unknown"))
    }

    @Test(timeout = 10000)
    fun optionalCityFieldsMayBeAbsentOrNull() = runBlocking {
        for (optionalFields in listOf("", """, "country":null, "admin1":null, "timezone":null""")) {
            respond("""{"results":[{"id":1,"name":"City","latitude":1.5,"longitude":2.5$optionalFields}]}""")
            val city = service.searchCities("City").single()
            assertEquals(1, city.id)
            assertNull(city.country)
            assertNull(city.admin1)
            assertNull(city.timezone)
        }
    }

    @Test(timeout = 10000)
    fun ignoresUnmodelledApiMetadata() = runBlocking {
        respond(fixture("CitySearchSuccess.json").replaceFirst("{", """{"generationtime_ms":0.5,"""))
        assertEquals(listOf(londonDto()), service.searchCities("London"))
    }

    @Test(timeout = 10000)
    fun sendsExactParametersAndEncodesCityName() = runBlocking {
        respond("{}")
        service.searchCities("São Paulo & York")
        val request = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        val url = checkNotNull(request.requestUrl)
        assertEquals("GET", request.method)
        assertEquals("/v1/search", url.encodedPath)
        assertEquals(setOf("name", "count", "language"), url.queryParameterNames)
        assertEquals("São Paulo & York", url.queryParameter("name"))
        assertEquals("10", url.queryParameter("count"))
        assertEquals("en", url.queryParameter("language"))
    }

    @Test(timeout = 10000)
    fun malformedJsonFailsInsteadOfReturningEmptyList() = runBlocking {
        respond("not json")
        expectFailure<SerializationException> { service.searchCities("London") }
        Unit
    }

    @Test(timeout = 10000)
    fun missingRequiredCityFieldsFailDecoding() = runBlocking {
        for (field in listOf("id", "name", "latitude", "longitude")) {
            val json = fixture("CitySearchSuccess.json")
            val malformed = json.replace(Regex("\"$field\"\\s*:\\s*(\"[^\"]*\"|[-\\d.]+),?"), "")
            respond(malformed)
            expectFailure<SerializationException> { service.searchCities("London") }
        }
    }

    @Test(timeout = 10000)
    fun wrongResultsShapeAndNullCityFailDecoding() = runBlocking {
        for (json in listOf("""{"results":{}}""", """{"results":[null]}""")) {
            respond(json)
            expectFailure<SerializationException> { service.searchCities("London") }
        }
    }

    @Test(timeout = 10000)
    fun invalidCoordinateFailsDecoding() = runBlocking {
        respond(fixture("CitySearchSuccess.json").replace("51.5085", "\"invalid\""))
        expectFailure<SerializationException> { service.searchCities("London") }
        Unit
    }

    @Test(timeout = 10000)
    fun httpFailuresPreserveStatusCode() = runBlocking {
        for (status in listOf(400, 429, 500)) {
            server.enqueue(MockResponse().setResponseCode(status).setBody("unavailable"))
            val error = expectFailure<HttpException> { service.searchCities("London") }
            assertEquals(status, error.code())
        }
    }

    @Test(timeout = 10000)
    fun emptyHttpBodyFailsDecoding() = runBlocking {
        respond("")
        expectFailure<SerializationException> { service.searchCities("London") }
        Unit
    }

    @Test(timeout = 10000)
    fun noContentResponseIsInvalidRatherThanEmptyResults() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        val error = expectFailure<InvalidResponseException> { service.searchCities("London") }
        assertEquals("Unable to read the server response.", error.message)
    }

    @Test(timeout = 10000)
    fun transportFailurePropagates() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        expectFailure<IOException> { service.searchCities("London") }
        Unit
    }

    private fun respond(json: String) {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(json))
    }
}
