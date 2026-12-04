package com.bal1st1k.geminiwidget.weather

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.gemini.HttpGetTransport
import com.bal1st1k.geminiwidget.gemini.UrlConnectionHttpTransport
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class GeocodedLocation(
    val name: String,
    val country: String?,
    val admin1: String?,
    val latitude: Double,
    val longitude: Double
)

data class CurrentWeather(
    val time: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val humidityPercent: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val weatherDescription: String,
    val windSpeedKmh: Double
)

data class DailyForecast(
    val date: String,
    val weatherCode: Int,
    val weatherDescription: String,
    val tempMinC: Double,
    val tempMaxC: Double,
    val precipitationSumMm: Double
)

data class WeatherForecast(
    val location: GeocodedLocation,
    val timezone: String,
    val current: CurrentWeather,
    val daily: List<DailyForecast>
)

class WeatherApiException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Zero-dependency Open-Meteo geocoding and weather forecast client using [HttpGetTransport].
 */
class OpenMeteoClient(
    private val transport: HttpGetTransport = UrlConnectionHttpTransport(),
    private val geocodingBaseUrl: String = DEFAULT_GEOCODING_URL,
    private val forecastBaseUrl: String = DEFAULT_FORECAST_URL,
    private val languageProvider: () -> String = { DEFAULT_GEOCODING_LANGUAGE }
) {

    fun getWeather(city: String, days: Int = DEFAULT_FORECAST_DAYS): WeatherForecast {
        val trimmedCity = city.trim()
        require(trimmedCity.isNotEmpty()) { "City name must not be blank" }

        val clampedDays = days.coerceIn(1, MAX_FORECAST_DAYS)
        val location = geocode(trimmedCity)
        return fetchForecast(location, clampedDays)
    }

    fun geocode(city: String): GeocodedLocation {
        val encodedName = URLEncoder.encode(city.trim(), StandardCharsets.UTF_8.name())
        val lang = languageProvider().trim().ifEmpty { DEFAULT_GEOCODING_LANGUAGE }
        val encodedLang = URLEncoder.encode(lang, StandardCharsets.UTF_8.name())
        val url = "$geocodingBaseUrl?name=$encodedName&count=1&language=$encodedLang&format=json"
        val json = executeGetJson(url, "Open-Meteo geocoding")

        val results = json.optJSONArray("results")
        if (results == null || results.length() == 0) {
            throw WeatherApiException("City not found: $city")
        }

        val first = results.optJSONObject(0)
            ?: throw WeatherApiException("Invalid geocoding entry for city: $city")
        val lat = first.optDouble("latitude", Double.NaN)
        val lon = first.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) {
            throw WeatherApiException("Missing coordinates in geocoding response for: $city")
        }
        return GeocodedLocation(
            name = first.optTrimmedString("name") ?: city.trim(),
            country = first.optTrimmedString("country"),
            admin1 = first.optTrimmedString("admin1"),
            latitude = lat,
            longitude = lon
        )
    }

    private fun fetchForecast(location: GeocodedLocation, days: Int): WeatherForecast {
        val url = buildString {
            append(forecastBaseUrl)
            append("?latitude=").append(location.latitude)
            append("&longitude=").append(location.longitude)
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum")
            append("&timezone=auto")
            append("&forecast_days=").append(days)
        }

        val json = executeGetJson(url, "Open-Meteo forecast")
        val timezone = json.optTrimmedString("timezone") ?: "auto"

        val currentObj = json.optJSONObject("current")
            ?: throw WeatherApiException("Missing 'current' weather block in Open-Meteo response")
        val temperatureC = currentObj.optDouble("temperature_2m", Double.NaN)
        if (temperatureC.isNaN()) {
            throw WeatherApiException("Missing 'temperature_2m' in Open-Meteo response")
        }
        val currentCode = currentObj.optInt("weather_code", -1)
        val current = CurrentWeather(
            time = currentObj.optTrimmedString("time").orEmpty(),
            temperatureC = temperatureC,
            apparentTemperatureC = currentObj.optDouble("apparent_temperature", temperatureC),
            humidityPercent = currentObj.optInt("relative_humidity_2m", 0),
            precipitationMm = currentObj.optDouble("precipitation", 0.0),
            weatherCode = currentCode,
            weatherDescription = describeWeatherCode(currentCode),
            windSpeedKmh = currentObj.optDouble("wind_speed_10m", 0.0)
        )

        val dailyList = parseDailyForecast(json.optJSONObject("daily"))
        return WeatherForecast(
            location = location,
            timezone = timezone,
            current = current,
            daily = dailyList
        )
    }

    private fun parseDailyForecast(dailyObj: JSONObject?): List<DailyForecast> {
        if (dailyObj == null) return emptyList()
        val dates = dailyObj.optJSONArray("time") ?: return emptyList()
        val codes = dailyObj.optJSONArray("weather_code")
        val maxTemps = dailyObj.optJSONArray("temperature_2m_max")
        val minTemps = dailyObj.optJSONArray("temperature_2m_min")
        val precip = dailyObj.optJSONArray("precipitation_sum")

        val result = ArrayList<DailyForecast>(dates.length())
        for (i in 0 until dates.length()) {
            val code = codes?.optInt(i, -1) ?: -1
            result.add(
                DailyForecast(
                    date = dates.optString(i, ""),
                    weatherCode = code,
                    weatherDescription = describeWeatherCode(code),
                    tempMinC = minTemps?.optDouble(i, Double.NaN) ?: Double.NaN,
                    tempMaxC = maxTemps?.optDouble(i, Double.NaN) ?: Double.NaN,
                    precipitationSumMm = precip?.optDouble(i, 0.0) ?: 0.0
                )
            )
        }
        return result
    }

    private fun executeGetJson(url: String, label: String): JSONObject {
        val response = transport.get(url)
        if (response.statusCode !in 200..299) {
            throw WeatherApiException("$label failed with HTTP ${response.statusCode}: ${response.body.take(200)}")
        }
        return try {
            JSONObject(response.body)
        } catch (e: JSONException) {
            throw WeatherApiException("Invalid JSON from $label: ${e.message}", e)
        }
    }

    companion object {
        const val DEFAULT_GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
        const val DEFAULT_FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
        const val DEFAULT_GEOCODING_LANGUAGE = "en"
        const val DEFAULT_FORECAST_DAYS = 3
        const val MAX_FORECAST_DAYS = 16

        fun describeWeatherCode(code: Int): String = when (code) {
            0 -> "Clear sky"
            1 -> "Mainly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            45 -> "Fog"
            48 -> "Depositing rime fog"
            51 -> "Light drizzle"
            53 -> "Moderate drizzle"
            55 -> "Dense drizzle"
            56 -> "Light freezing drizzle"
            57 -> "Dense freezing drizzle"
            61 -> "Slight rain"
            63 -> "Moderate rain"
            65 -> "Heavy rain"
            66 -> "Light freezing rain"
            67 -> "Heavy freezing rain"
            71 -> "Slight snowfall"
            73 -> "Moderate snowfall"
            75 -> "Heavy snowfall"
            77 -> "Snow grains"
            80 -> "Slight rain showers"
            81 -> "Moderate rain showers"
            82 -> "Violent rain showers"
            85 -> "Slight snow showers"
            86 -> "Heavy snow showers"
            95 -> "Thunderstorm"
            96 -> "Thunderstorm with slight hail"
            99 -> "Thunderstorm with heavy hail"
            else -> "Unknown ($code)"
        }
    }
}
