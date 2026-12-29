package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Calendar

data class GeoResult(val name: String, val lat: Double, val lon: Double)
data class WakeForecast(val precipProbPercent: Int, val tempC: Double, val description: String)

/**
 * Picks the hour `hour` (0-23, local time of the place) from a Google Weather API hours:lookup response.
 * The list starts at the current hour, so the first match is the next time it is `hour`:00.
 */
fun parseGoogleHourly(body: String, hour: Int): WakeForecast? {
    val hours = JSONObject(body).optJSONArray("forecastHours") ?: return null
    for (i in 0 until hours.length()) {
        val h = hours.optJSONObject(i) ?: continue
        if (h.optJSONObject("displayDateTime")?.optInt("hours", -1) != hour) continue
        val temp = h.optJSONObject("temperature") ?: return null
        var c = temp.optDouble("degrees", Double.NaN)
        if (c.isNaN()) return null
        if (temp.optString("unit") == "FAHRENHEIT") c = (c - 32.0) * 5.0 / 9.0
        val precip = h.optJSONObject("precipitation")?.optJSONObject("probability")?.optInt("percent", 0) ?: 0
        val text = h.optJSONObject("weatherCondition")?.optJSONObject("description")?.optString("text", "").orEmpty()
        val desc = when {
            precip >= 70 -> "Heavy rain likely"
            precip >= 40 -> "Rain possible"
            text.isNotBlank() -> text
            else -> "Clear enough"
        }
        return WakeForecast(precip, c, desc)
    }
    return null
}

/** OpenWeather when a key is available (built-in or entered in Settings); otherwise, or if it fails, Open-Meteo (no key). */
object WeatherApi {
    @Volatile private var owKey: String = ""
    @Volatile private var appContext: Context? = null
    private val googleKey: String get() = BuildConfig.GOOGLE_WEATHER_KEY

    fun init(context: Context) {
        appContext = context.applicationContext
        val user = SecretStore.get(context, "openweather_key")
        owKey = if (user.isNotBlank()) user else BuildConfig.OPENWEATHER_KEY
    }

    fun setUserKey(context: Context, key: String) {
        SecretStore.put(context, "openweather_key", key.trim())
        init(context)
    }

    fun providerName(): String = when {
        googleKey.isNotBlank() -> "Google"
        owKey.isNotBlank() -> "OpenWeather"
        else -> "Open-Meteo"
    }

    fun creditUrl(): String = when (providerName()) {
        "Google" -> "https://developers.google.com/maps/documentation/weather"
        "OpenWeather" -> "https://openweathermap.org/"
        else -> "https://open-meteo.com/"
    }

    /** City to coordinates with Android's built-in geocoder (no key, no third-party licence). */
    private suspend fun geocodeDevice(city: String): Result<GeoResult> = withContext(Dispatchers.IO) {
        try {
            val ctx = appContext ?: return@withContext Result.failure(Exception("Not ready"))
            if (!android.location.Geocoder.isPresent()) return@withContext Result.failure(Exception("No geocoder on this phone"))
            @Suppress("DEPRECATION")
            val a = android.location.Geocoder(ctx, java.util.Locale.getDefault()).getFromLocationName(city.trim(), 1)?.firstOrNull()
                ?: return@withContext Result.failure(Exception("City not found"))
            val name = listOfNotNull(a.locality ?: a.subAdminArea ?: a.featureName, a.countryName).joinToString(", ")
            Result.success(GeoResult(name.ifBlank { city.trim() }, a.latitude, a.longitude))
        } catch (e: Exception) {
            Result.failure(Exception("City lookup failed"))
        }
    }

    /** Google Weather API (hourly forecast). Errors never include the URL, because it contains the API key. */
    private suspend fun forecastGoogle(lat: Double, lon: Double, hour: Int): Result<WakeForecast> = withContext(Dispatchers.IO) {
        try {
            val url = "https://weather.googleapis.com/v1/forecast/hours:lookup?key=$googleKey" +
                "&location.latitude=$lat&location.longitude=$lon&hours=24"
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            try {
                c.setRequestProperty("User-Agent", "AllOnApp/1.0 (Android)")
                c.connectTimeout = 8000
                c.readTimeout = 8000
                val code = c.responseCode
                if (code !in 200..299) return@withContext Result.failure(Exception("Weather service error $code"))
                val f = parseGoogleHourly(c.inputStream.bufferedReader().readText(), hour)
                if (f == null) Result.failure(Exception("No forecast for that time")) else Result.success(f)
            } finally {
                c.disconnect()
            }
        } catch (e: Exception) {
            Result.failure(Exception("Weather unavailable"))
        }
    }

    private fun descFor(precip: Int) = when {
        precip >= 70 -> "Heavy rain likely"
        precip >= 40 -> "Rain possible"
        else -> "Clear enough"
    }

    private suspend fun geocodeOpenWeather(city: String): Result<GeoResult> = withContext(Dispatchers.IO) {
        try {
            val q = URLEncoder.encode(city.trim(), "UTF-8")
            val arr = JSONArray(httpGet("https://api.openweathermap.org/geo/1.0/direct?q=$q&limit=1&appid=$owKey"))
            if (arr.length() == 0) return@withContext Result.failure(Exception("City not found"))
            val r = arr.getJSONObject(0)
            Result.success(GeoResult(r.optString("name", city) + ", " + r.optString("country", ""), r.getDouble("lat"), r.getDouble("lon")))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 5-day / 3-hour forecast (free OpenWeather plan): picks the step closest to the next time it is `hour`:00. */
    private suspend fun forecastOpenWeather(lat: Double, lon: Double, hour: Int): Result<WakeForecast> = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject(httpGet("https://api.openweathermap.org/data/2.5/forecast?lat=$lat&lon=$lon&units=metric&appid=$owKey"))
            val list = json.getJSONArray("list")
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
            var best: JSONObject? = null
            var bestDiff = Long.MAX_VALUE
            for (i in 0 until list.length()) {
                val e = list.getJSONObject(i)
                val diff = kotlin.math.abs(e.getLong("dt") * 1000L - target)
                if (diff < bestDiff) { bestDiff = diff; best = e }
            }
            val e = best
            if (e == null || bestDiff > 3 * 3_600_000L) return@withContext Result.failure(Exception("No forecast for that time"))
            val precip = (e.optDouble("pop", 0.0) * 100).toInt()
            Result.success(WakeForecast(precip, e.getJSONObject("main").getDouble("temp"), descFor(precip)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun geocode(city: String): Result<GeoResult> {
        if (googleKey.isNotBlank()) return geocodeDevice(city)
        if (owKey.isNotBlank()) {
            val r = geocodeOpenWeather(city)
            if (r.isSuccess) return r
        }
        return geocodeOpenMeteo(city)
    }

    private suspend fun geocodeOpenMeteo(city: String): Result<GeoResult> = withContext(Dispatchers.IO) {
        try {
            val q = URLEncoder.encode(city.trim(), "UTF-8")
            val json = JSONObject(
                httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1")
            )
            val results = json.optJSONArray("results")
            if (results == null || results.length() == 0) {
                return@withContext Result.failure(Exception("City not found"))
            }
            val r = results.getJSONObject(0)
            Result.success(
                GeoResult(
                    name = r.optString("name", city) + ", " + r.optString("country", ""),
                    lat = r.getDouble("latitude"),
                    lon = r.getDouble("longitude")
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Forecast precipitation probability + temp for the given hour (0-23), for today. */
    suspend fun forecastForHour(lat: Double, lon: Double, hour: Int): Result<WakeForecast> {
        if (googleKey.isNotBlank()) return forecastGoogle(lat, lon, hour)
        if (owKey.isNotBlank()) {
            val r = forecastOpenWeather(lat, lon, hour)
            if (r.isSuccess) return r
        }
        return forecastOpenMeteo(lat, lon, hour)
    }

    private suspend fun forecastOpenMeteo(lat: Double, lon: Double, hour: Int): Result<WakeForecast> =
        withContext(Dispatchers.IO) {
            try {
                val json = JSONObject(
                    httpGet(
                        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                            "&hourly=precipitation_probability,temperature_2m&timezone=auto&forecast_days=1"
                    )
                )
                val hourly = json.getJSONObject("hourly")
                val times = hourly.getJSONArray("time")
                var idx = hour.coerceIn(0, times.length() - 1)
                // find the entry matching the requested hour of day, fallback to clamp
                for (i in 0 until times.length()) {
                    val t = times.getString(i) // e.g. 2026-09-29T06:00
                    val h = t.substringAfter("T").substringBefore(":").toIntOrNull()
                    if (h == hour) { idx = i; break }
                }
                val precip = hourly.getJSONArray("precipitation_probability").getInt(idx)
                val temp = hourly.getJSONArray("temperature_2m").getDouble(idx)
                val desc = when {
                    precip >= 70 -> "Heavy rain likely"
                    precip >= 40 -> "Rain possible"
                    else -> "Clear enough"
                }
                Result.success(WakeForecast(precip, temp, desc))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
