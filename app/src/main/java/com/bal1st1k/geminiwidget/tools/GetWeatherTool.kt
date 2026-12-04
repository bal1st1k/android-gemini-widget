package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.config.optTrimmedString
import com.bal1st1k.geminiwidget.weather.OpenMeteoClient
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fetches current weather and multi-day daily forecast via Open-Meteo.
 */
class GetWeatherTool(
    private val weatherClient: OpenMeteoClient,
    private val defaultCityProvider: () -> String
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Fetches current weather conditions and daily forecast for a city using Open-Meteo. " +
            "Uses the user's configured default city when 'city' is omitted."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "city",
                    JSONObject().apply {
                        put("type", "string")
                        put("description", "City name (e.g. Kyiv, London). Optional; defaults to configured city.")
                    }
                )
                put(
                    "days",
                    JSONObject().apply {
                        put("type", "integer")
                        put("description", "Number of forecast days (1 to 16). Defaults to 3.")
                    }
                )
            }
        )
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        val rawCity = arguments.optTrimmedString("city").orEmpty()
        val city = rawCity.ifEmpty { defaultCityProvider().trim() }
        if (city.isEmpty()) {
            return ToolExecutionResult(
                ok = false,
                payload = JSONObject().put("error", "No city specified and default city is empty."),
                displaySummary = "missing city"
            )
        }

        val days = if (arguments.has("days") && !arguments.isNull("days")) {
            arguments.optInt("days", OpenMeteoClient.DEFAULT_FORECAST_DAYS)
        } else {
            OpenMeteoClient.DEFAULT_FORECAST_DAYS
        }

        val forecast = weatherClient.getWeather(city = city, days = days)

        val dailyArray = JSONArray()
        for (day in forecast.daily) {
            dailyArray.put(
                JSONObject().apply {
                    put("date", day.date)
                    put("weather_code", day.weatherCode)
                    put("weather_description", day.weatherDescription)
                    if (!day.tempMinC.isNaN()) put("temp_min_c", day.tempMinC)
                    if (!day.tempMaxC.isNaN()) put("temp_max_c", day.tempMaxC)
                    put("precipitation_sum_mm", day.precipitationSumMm)
                }
            )
        }

        val payload = JSONObject().apply {
            put(
                "location",
                JSONObject().apply {
                    put("name", forecast.location.name)
                    if (forecast.location.country != null) put("country", forecast.location.country)
                    if (forecast.location.admin1 != null) put("region", forecast.location.admin1)
                    put("latitude", forecast.location.latitude)
                    put("longitude", forecast.location.longitude)
                    put("timezone", forecast.timezone)
                }
            )
            put(
                "current",
                JSONObject().apply {
                    put("time", forecast.current.time)
                    put("temperature_c", forecast.current.temperatureC)
                    put("apparent_temperature_c", forecast.current.apparentTemperatureC)
                    put("humidity_percent", forecast.current.humidityPercent)
                    put("precipitation_mm", forecast.current.precipitationMm)
                    put("weather_code", forecast.current.weatherCode)
                    put("weather_description", forecast.current.weatherDescription)
                    put("wind_speed_kmh", forecast.current.windSpeedKmh)
                }
            )
            put("daily", dailyArray)
        }

        val summary = "${forecast.location.name}: ${forecast.current.temperatureC}°C, ${forecast.current.weatherDescription}"
        return ToolExecutionResult(
            ok = true,
            payload = payload,
            displaySummary = summary
        )
    }

    companion object {
        const val NAME = "get_weather"
    }
}
