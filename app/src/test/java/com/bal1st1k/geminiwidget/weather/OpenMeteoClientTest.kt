package com.bal1st1k.geminiwidget.weather

import com.bal1st1k.geminiwidget.gemini.HttpGetTransport
import com.bal1st1k.geminiwidget.gemini.HttpResponse
import com.bal1st1k.geminiwidget.tools.GetWeatherTool
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoClientTest {

    private class FakeGetTransport(
        private val responder: (String) -> HttpResponse
    ) : HttpGetTransport {
        val recordedUrls = mutableListOf<String>()

        override fun get(url: String, headers: Map<String, String>): HttpResponse {
            recordedUrls.add(url)
            return responder(url)
        }
    }

    private fun sampleGeocodeJson(name: String = "Киев", lat: Double = 50.45466, lon: Double = 30.5238): String =
        JSONObject().apply {
            put(
                "results",
                JSONArray().put(
                    JSONObject().apply {
                        put("name", name)
                        put("country", "Украина")
                        put("admin1", "Киев")
                        put("latitude", lat)
                        put("longitude", lon)
                    }
                )
            )
        }.toString()

    private fun sampleForecastJson(): String =
        JSONObject().apply {
            put("timezone", "Europe/Kyiv")
            put(
                "current",
                JSONObject().apply {
                    put("time", "2026-11-29T23:45")
                    put("temperature_2m", 2.5)
                    put("relative_humidity_2m", 84)
                    put("apparent_temperature", -1.2)
                    put("precipitation", 0.3)
                    put("weather_code", 61)
                    put("wind_speed_10m", 14.2)
                }
            )
            put(
                "daily",
                JSONObject().apply {
                    put("time", JSONArray(listOf("2026-11-29", "2026-11-30", "2026-12-01")))
                    put("weather_code", JSONArray(listOf(61, 2, 0)))
                    put("temperature_2m_max", JSONArray(listOf(4.0, 5.5, 3.0)))
                    put("temperature_2m_min", JSONArray(listOf(0.5, -1.0, -2.5)))
                    put("precipitation_sum", JSONArray(listOf(3.2, 0.0, 0.0)))
                }
            )
        }.toString()

    @Test
    fun getWeather_geocodesAndParsesCurrentAndThreeDayForecast() {
        val transport = FakeGetTransport { url ->
            if (url.startsWith(OpenMeteoClient.DEFAULT_GEOCODING_URL)) {
                HttpResponse(200, sampleGeocodeJson())
            } else {
                HttpResponse(200, sampleForecastJson())
            }
        }

        val client = OpenMeteoClient(transport)
        val forecast = client.getWeather("New York")

        assertEquals(2, transport.recordedUrls.size)
        val geocodeUrl = transport.recordedUrls[0]
        assertTrue(geocodeUrl.contains("name=New+York"))
        assertTrue(geocodeUrl.contains("count=1"))
        assertTrue(geocodeUrl.contains("language=en"))
        assertTrue(geocodeUrl.contains("format=json"))

        val forecastUrl = transport.recordedUrls[1]
        assertTrue(forecastUrl.contains("latitude=50.45466"))
        assertTrue(forecastUrl.contains("longitude=30.5238"))
        assertTrue(forecastUrl.contains("timezone=auto"))
        assertTrue(forecastUrl.contains("forecast_days=3"))

        assertEquals("Киев", forecast.location.name)
        assertEquals("Europe/Kyiv", forecast.timezone)
        assertEquals(2.5, forecast.current.temperatureC, 0.001)
        assertEquals(-1.2, forecast.current.apparentTemperatureC, 0.001)
        assertEquals(84, forecast.current.humidityPercent)
        assertEquals(0.3, forecast.current.precipitationMm, 0.001)
        assertEquals(61, forecast.current.weatherCode)
        assertEquals("Slight rain", forecast.current.weatherDescription)
        assertEquals(14.2, forecast.current.windSpeedKmh, 0.001)

        assertEquals(3, forecast.daily.size)
        assertEquals("2026-11-29", forecast.daily[0].date)
        assertEquals(0.5, forecast.daily[0].tempMinC, 0.001)
        assertEquals(4.0, forecast.daily[0].tempMaxC, 0.001)
        assertEquals(3.2, forecast.daily[0].precipitationSumMm, 0.001)
        assertEquals("Clear sky", forecast.daily[2].weatherDescription)
    }

    @Test(expected = WeatherApiException::class)
    fun getWeather_missingResults_throwsWeatherApiException() {
        val transport = FakeGetTransport {
            HttpResponse(200, JSONObject().put("results", JSONArray()).toString())
        }
        OpenMeteoClient(transport).getWeather("NoSuchCity123")
    }

    @Test(expected = WeatherApiException::class)
    fun getWeather_httpError_throwsWeatherApiException() {
        val transport = FakeGetTransport {
            HttpResponse(503, "Service Unavailable")
        }
        OpenMeteoClient(transport).getWeather("Kyiv")
    }

    @Test
    fun getWeatherTool_fallsBackToDefaultCityWhenCityOmitted() {
        val transport = FakeGetTransport { url ->
            if (url.startsWith(OpenMeteoClient.DEFAULT_GEOCODING_URL)) {
                HttpResponse(200, sampleGeocodeJson(name = "Kyiv"))
            } else {
                HttpResponse(200, sampleForecastJson())
            }
        }
        val tool = GetWeatherTool(
            weatherClient = OpenMeteoClient(transport),
            defaultCityProvider = { "Kyiv" }
        )

        val result = tool.execute(JSONObject())

        assertTrue(result.ok)
        assertTrue(transport.recordedUrls[0].contains("name=Kyiv"))
        assertEquals("Kyiv", result.payload.getJSONObject("location").getString("name"))
        assertEquals(2.5, result.payload.getJSONObject("current").getDouble("temperature_c"), 0.001)
        assertEquals(3, result.payload.getJSONArray("daily").length())
    }

    @Test
    fun getWeatherTool_usesExplicitCityAndDaysWhenProvided() {
        val transport = FakeGetTransport { url ->
            if (url.startsWith(OpenMeteoClient.DEFAULT_GEOCODING_URL)) {
                HttpResponse(200, sampleGeocodeJson(name = "Lviv", lat = 49.84, lon = 24.03))
            } else {
                HttpResponse(200, sampleForecastJson())
            }
        }
        val tool = GetWeatherTool(
            weatherClient = OpenMeteoClient(transport),
            defaultCityProvider = { "Kyiv" }
        )

        val result = tool.execute(JSONObject().put("city", "Lviv").put("days", 5))

        assertTrue(result.ok)
        assertTrue(transport.recordedUrls[0].contains("name=Lviv"))
        assertTrue(transport.recordedUrls[1].contains("forecast_days=5"))
    }

    @Test
    fun getWeatherTool_blankCityAndBlankDefault_returnsError() {
        val transport = FakeGetTransport { HttpResponse(200, "{}") }
        val tool = GetWeatherTool(
            weatherClient = OpenMeteoClient(transport),
            defaultCityProvider = { "  " }
        )

        val result = tool.execute(JSONObject())

        assertFalse(result.ok)
        assertTrue(transport.recordedUrls.isEmpty())
    }

    @Test
    fun geocode_respectsConfiguredLanguageProvider() {
        val transport = FakeGetTransport {
            HttpResponse(200, sampleGeocodeJson(name = "Kyiv"))
        }
        val client = OpenMeteoClient(transport = transport, languageProvider = { "uk" })

        client.geocode("Kyiv")

        assertTrue(transport.recordedUrls[0].contains("language=uk"))
    }

    @Test
    fun getWeatherTool_jsonNullCityFallsBackToDefaultCity() {
        val transport = FakeGetTransport { url ->
            if (url.startsWith(OpenMeteoClient.DEFAULT_GEOCODING_URL)) {
                HttpResponse(200, sampleGeocodeJson(name = "Kyiv"))
            } else {
                HttpResponse(200, sampleForecastJson())
            }
        }
        val tool = GetWeatherTool(
            weatherClient = OpenMeteoClient(transport),
            defaultCityProvider = { "Kyiv" }
        )

        val result = tool.execute(JSONObject().put("city", JSONObject.NULL))
        assertTrue(result.ok)
        assertTrue(transport.recordedUrls[0].contains("name=Kyiv"))
    }

    @Test(expected = WeatherApiException::class)
    fun getWeather_missingTemperatureField_throwsWeatherApiException() {
        val brokenForecast = JSONObject().apply {
            put("timezone", "Europe/Kyiv")
            put("current", JSONObject().put("time", "2026-11-29T23:45"))
        }.toString()
        val transport = FakeGetTransport { url ->
            if (url.startsWith(OpenMeteoClient.DEFAULT_GEOCODING_URL)) {
                HttpResponse(200, sampleGeocodeJson(name = "Kyiv"))
            } else {
                HttpResponse(200, brokenForecast)
            }
        }
        OpenMeteoClient(transport).getWeather("Kyiv")
    }
}
