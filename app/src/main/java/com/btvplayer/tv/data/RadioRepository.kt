package com.btvplayer.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class RadioRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    /**
     * Verified Egyptian & Arabic public live streams as instant built-in defaults.
     * Users can also refresh directly from the free open-source radio-browser.info EG directory.
     */
    fun builtInEgyptianStations(): List<RadioStation> = listOf(
        RadioStation(
            id = "eg_on_sport",
            nameAr = "أون سبورت إف إم",
            nameEn = "On Sport FM",
            frequency = "93.7 FM",
            streamUrl = "https://carina.streamerr.co:2020/stream/OnSportFM",
            descriptionAr = "إذاعة رياضية مصرية • تحليل ومتابعة مباشرة",
            descriptionEn = "Egyptian sports radio - live talk and analysis",
            accentHex = "#22C55E"
        ),
        RadioStation(
            id = "eg_quran_cairo",
            nameAr = "إذاعة القرآن الكريم من القاهرة",
            nameEn = "Quran Radio Cairo",
            frequency = "98.2 FM",
            streamUrl = "https://stream.radiojar.com/8s5u5tpdtwzuv",
            descriptionAr = "بث مباشر متواصل • تلاوة مباركة من القاهرة",
            descriptionEn = "Live continuous Quran recitation from Cairo",
            accentHex = "#D97706"
        ),
        RadioStation(
            id = "eg_quran_haram",
            nameAr = "إذاعة القرآن الكريم (مباشر)",
            nameEn = "Quran Live Broadcast",
            frequency = "LIVE",
            streamUrl = "https://n0a.radiojar.com/0tpy1h0kxtzuv",
            descriptionAr = "تلاوات خاشعة على مدار الساعة",
            descriptionEn = "24/7 Quran live radio stream",
            accentHex = "#B45309"
        ),
        RadioStation(
            id = "eg_mustafa_ismail",
            nameAr = "إذاعة الشيخ مصطفى إسماعيل",
            nameEn = "Sheikh Mustafa Ismail",
            frequency = "Cairo",
            streamUrl = "https://qurango.net/radio/mustafa_ismail",
            descriptionAr = "نوادر التلاوات المصرية الأصيلة",
            descriptionEn = "Classic Egyptian Quran recitations",
            accentHex = "#0D9488"
        ),
        RadioStation(
            id = "eg_yasser_aldosari",
            nameAr = "إذاعة ياسر الدوسري",
            nameEn = "Yasser Al-Dosari Radio",
            frequency = "LIVE",
            streamUrl = "https://qurango.net/radio/yasser_aldosari",
            descriptionAr = "تلاوات مرتلة بجودة عالية",
            descriptionEn = "High quality Quran recitations",
            accentHex = "#0284C7"
        ),
        RadioStation(
            id = "eg_umm_kulthum",
            nameAr = "إذاعة أم كلثوم (طرب مصري)",
            nameEn = "Umm Kulthum Classic",
            frequency = "Classic",
            streamUrl = "https://stream.zeno.fm/zsgrfxg71s8uv",
            descriptionAr = "روائع كوكب الشرق على مدار اليوم",
            descriptionEn = "Timeless Egyptian classic songs",
            accentHex = "#BE185D"
        ),
        RadioStation(
            id = "eg_mix_fm",
            nameAr = "ميكس إف إم مصر",
            nameEn = "Mix FM Egypt",
            frequency = "87.8 FM",
            streamUrl = "https://stream-29.zeno.fm/na3vpvn10qruv",
            descriptionAr = "موسيقى ومنوعات مصرية وعالمية",
            descriptionEn = "Egyptian & international variety hits",
            accentHex = "#7C3AED"
        ),
        RadioStation(
            id = "eg_arab_mix_drama",
            nameAr = "أراب ميكس دراما",
            nameEn = "Arab Mix Drama",
            frequency = "FM",
            streamUrl = "https://stream.zeno.fm/egynebf171zuv.acc",
            descriptionAr = "دراما وإذاعات مصرية منوعة",
            descriptionEn = "Arabic drama & variety radio",
            accentHex = "#EA580C"
        ),
        RadioStation(
            id = "eg_arab_mix_256",
            nameAr = "أراب ميكس 256",
            nameEn = "Arab Mix 256",
            frequency = "HD",
            streamUrl = "https://stream.zeno.fm/wvqgc9kb1d0uv",
            descriptionAr = "أغاني وموسيقى عربية حديثة",
            descriptionEn = "Modern Arabic music & hits",
            accentHex = "#2563EB"
        )
    )

    suspend fun fetchLiveEgyptianDirectory(): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/EG?limit=24&order=clickcount&reverse=true")
                .header("User-Agent", "B-Tv-Player/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONArray(resp.body?.string().orEmpty())
                val colors = listOf("#D97706", "#0EA5E9", "#BE185D", "#10B981", "#7C3AED", "#EA580C")
                val list = mutableListOf<RadioStation>()
                val seenUrls = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val name = o.optString("name").trim()
                    val url = o.optString("url_resolved").ifBlank { o.optString("url") }.trim()
                    if (name.isBlank() || url.isBlank() || !seenUrls.add(url)) continue
                    val bitrate = o.optInt("bitrate", 0)
                    val freq = if (bitrate > 0) "${bitrate} kbps" else "LIVE"
                    list.add(
                        RadioStation(
                            id = "rb_${o.optString("stationuuid", "$i")}",
                            nameAr = name,
                            nameEn = name,
                            frequency = freq,
                            streamUrl = url,
                            descriptionAr = "بث مباشر • مصر",
                            descriptionEn = "Live stream • Egypt",
                            accentHex = colors[i % colors.size]
                        )
                    )
                }
                list
            }
        }
    }
}
