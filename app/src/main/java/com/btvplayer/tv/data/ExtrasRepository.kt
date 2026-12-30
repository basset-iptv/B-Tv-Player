package com.btvplayer.tv.data

import android.content.Context
import android.net.TrafficStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Weather, prayer times, data usage and a small speed test.
 *
 * Sources (all free, no API key):
 *  - Weather: Open-Meteo  https://api.open-meteo.com/v1/forecast
 *  - Prayer times: AlAdhan https://api.aladhan.com/v1/timings
 *  - Speed test: Cloudflare speed endpoint https://speed.cloudflare.com/__down
 * Data usage comes from Android's TrafficStats for this app's own UID, accumulated per month.
 */
class ExtrasRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val speedClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val prefs = context.getSharedPreferences("btv_extras", Context.MODE_PRIVATE)

    val cities: List<WeatherCity> = listOf(
        WeatherCity("cairo", "القاهرة", "Cairo", "EG", 30.0444, 31.2357),
        WeatherCity("giza", "الجيزة", "Giza", "EG", 30.0131, 31.2089),
        WeatherCity("alexandria", "الإسكندرية", "Alexandria", "EG", 31.2001, 29.9187),
        WeatherCity("mansoura", "المنصورة", "Mansoura", "EG", 31.0409, 31.3785),
        WeatherCity("riyadh", "الرياض", "Riyadh", "SA", 24.7136, 46.6753),
        WeatherCity("jeddah", "جدة", "Jeddah", "SA", 21.4858, 39.1925),
        WeatherCity("makkah", "مكة المكرمة", "Makkah", "SA", 21.3891, 39.8579),
        WeatherCity("dubai", "دبي", "Dubai", "AE", 25.2048, 55.2708),
        WeatherCity("doha", "الدوحة", "Doha", "QA", 25.2854, 51.5310),
        WeatherCity("amman", "عمّان", "Amman", "JO", 31.9539, 35.9106)
    )

    fun city(id: String): WeatherCity = cities.firstOrNull { it.id == id } ?: cities.first()

    private fun httpGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "B-Tv-Player/1.4 (Android TV)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    // ---------------- Weather ----------------

    suspend fun fetchWeather(cityId: String): Result<WeatherInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val c = city(cityId)
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${c.latitude}&longitude=${c.longitude}" +
                "&current=temperature_2m,weather_code,is_day&timezone=auto"
            val o = JSONObject(httpGet(url)).getJSONObject("current")
            val code = o.optInt("weather_code", 0)
            val isDay = o.optInt("is_day", 1) == 1
            WeatherInfo(
                cityId = c.id,
                tempC = o.optDouble("temperature_2m", 0.0),
                weatherCode = code,
                isDay = isDay,
                descriptionAr = weatherTextAr(code),
                descriptionEn = weatherTextEn(code)
            )
        }
    }

    private fun weatherTextAr(code: Int): String = when (code) {
        0 -> "صافي"
        1, 2 -> "غائم جزئياً"
        3 -> "غائم"
        45, 48 -> "شبورة"
        51, 53, 55, 56, 57 -> "رذاذ"
        61, 63, 65, 66, 67 -> "مطر"
        71, 73, 75, 77 -> "ثلج"
        80, 81, 82 -> "زخات مطر"
        85, 86 -> "زخات ثلج"
        95 -> "عاصفة رعدية"
        96, 99 -> "عاصفة رعدية ببرد"
        else -> "طقس متغير"
    }

    private fun weatherTextEn(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm with hail"
        else -> "Variable"
    }

    // ---------------- Prayer times ----------------

    suspend fun fetchPrayerTimes(cityId: String): Result<PrayerTimes> = withContext(Dispatchers.IO) {
        runCatching {
            val c = city(cityId)
            val method = when (c.countryCode) {
                "EG" -> 5   // Egyptian General Authority of Survey
                "SA" -> 4   // Umm al-Qura
                "AE" -> 8   // Dubai
                "QA" -> 10  // Qatar
                "JO" -> 23  // Jordan
                else -> 3   // Muslim World League
            }
            val url = "https://api.aladhan.com/v1/timings?latitude=${c.latitude}&longitude=${c.longitude}&method=$method"
            val root = JSONObject(httpGet(url))
            val data = root.getJSONObject("data")
            val t = data.getJSONObject("timings")
            val hijri = data.optJSONObject("date")?.optJSONObject("hijri")?.optString("date").orEmpty()
            PrayerTimes(
                cityId = c.id,
                fajr = clean(t.optString("Fajr")),
                sunrise = clean(t.optString("Sunrise")),
                dhuhr = clean(t.optString("Dhuhr")),
                asr = clean(t.optString("Asr")),
                maghrib = clean(t.optString("Maghrib")),
                isha = clean(t.optString("Isha")),
                hijriDate = hijri
            )
        }
    }

    private fun clean(v: String): String = v.substringBefore(" ").trim()

    // ---------------- Data usage ----------------

    private fun monthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = TimeZone.getDefault() }.format(Date())

    private fun uidTotalBytes(): Long {
        val uid = context.applicationInfo.uid
        val rx = TrafficStats.getUidRxBytes(uid)
        val tx = TrafficStats.getUidTxBytes(uid)
        if (rx == TrafficStats.UNSUPPORTED.toLong() && tx == TrafficStats.UNSUPPORTED.toLong()) return -1L
        return (if (rx > 0) rx else 0L) + (if (tx > 0) tx else 0L)
    }

    /** Samples TrafficStats and folds the delta into this month's counter. */
    fun sampleDataUsage(): DataUsageInfo {
        val total = uidTotalBytes()
        val key = monthKey()
        var monthBytes = prefs.getLong("month_bytes", 0L)
        var storedKey = prefs.getString("month_key", key) ?: key
        var lastTotal = prefs.getLong("last_total", 0L)
        if (storedKey != key) {
            storedKey = key
            monthBytes = 0L
            lastTotal = 0L
        }
        if (total >= 0) {
            val delta = if (lastTotal in 1..total) total - lastTotal else 0L
            monthBytes += delta
            lastTotal = total
            prefs.edit()
                .putLong("month_bytes", monthBytes)
                .putLong("last_total", lastTotal)
                .putString("month_key", storedKey)
                .apply()
        }
        return DataUsageInfo(
            monthBytes = monthBytes,
            sessionBytes = if (total >= 0) total else 0L,
            monthLabel = key
        )
    }

    fun resetDataUsage() {
        val total = uidTotalBytes()
        prefs.edit()
            .putLong("month_bytes", 0L)
            .putLong("last_total", if (total > 0) total else 0L)
            .putString("month_key", monthKey())
            .apply()
    }

    // ---------------- Speed test ----------------

    /** Downloads ~5 MB from Cloudflare's public speed endpoint and measures the throughput. */
    suspend fun runSpeedTest(): Result<SpeedTestResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bytesWanted = 5_000_000L
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=$bytesWanted")
                .header("User-Agent", "B-Tv-Player/1.4 (Android TV)")
                .build()
            val started = System.nanoTime()
            var read = 0L
            speedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val sink = okio.Buffer()
                resp.body?.source()?.let { src ->
                    while (read < bytesWanted) {
                        val n = src.read(sink, 64 * 1024)
                        if (n <= 0) break
                        read += n
                        sink.clear()
                    }
                }
            }
            val seconds = (System.nanoTime() - started) / 1_000_000_000.0
            val mbps = if (seconds > 0) (read * 8.0 / 1_000_000.0) / seconds else 0.0
            SpeedTestResult(downMbps = mbps, bytes = read, seconds = seconds)
        }
    }
}
