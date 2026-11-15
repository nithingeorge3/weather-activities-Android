# Networking — Phase 3

OpenMeteoServices shares an injectable OkHttpClient across two Retrofit instances
for the geocoding and forecast hosts. Base URLs are injectable for local tests.
CityService and ForecastService return data.dto types; internal Retrofit API
interfaces own HTTP annotations. Kotlin serialization ignores unknown metadata
while rejecting missing required data and malformed payloads.

Non-success HTTP responses throw HttpException; a successful response with no
body (204/205) throws InvalidResponseException. An empty 200 body fails decoding.
IO/decoding failures and coroutine cancellation propagate. No extra retry
framework or generic HTTP wrapper is used. See docs/PHASE_3_NETWORKING.md.
