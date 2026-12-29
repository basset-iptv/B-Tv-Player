package com.btvplayer.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class IptvRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun syncPlaylist(config: PlaylistConfig): Result<CachedCatalog> = withContext(Dispatchers.IO) {
        runCatching {
            when (config.type) {
                PlaylistType.DEMO -> demoCatalog(config.id)
                PlaylistType.M3U_URL -> parseM3uFromUrl(config.id, config.m3uUrl)
                PlaylistType.XTREAM -> fetchXtreamCatalog(config)
            }
        }
    }

    private fun normalizeServer(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
    }

    private fun httpGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "B-Tv-Player/1.0 (Android TV)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private suspend fun fetchXtreamCatalog(config: PlaylistConfig): CachedCatalog {
        val base = normalizeServer(config.serverUrl)
        val user = URLEncoder.encode(config.username.trim(), "UTF-8")
        val pass = URLEncoder.encode(config.password.trim(), "UTF-8")
        val api = "$base/player_api.php?username=$user&password=$pass"

        // Parallel fetch (faster QR add): categories + streams concurrently
        val (liveCatMap, vodCatMap, seriesCatMap, liveRaw, vodRaw, seriesRaw) = coroutineScope {
            val a = async(Dispatchers.IO) { fetchCategoryMap("$api&action=get_live_categories") }
            val b = async(Dispatchers.IO) { fetchCategoryMap("$api&action=get_vod_categories") }
            val c = async(Dispatchers.IO) { fetchCategoryMap("$api&action=get_series_categories") }
            val d = async(Dispatchers.IO) { runCatching { httpGet("$api&action=get_live_streams") }.getOrDefault("[]") }
            val e = async(Dispatchers.IO) { runCatching { httpGet("$api&action=get_vod_streams") }.getOrDefault("[]") }
            val g = async(Dispatchers.IO) { runCatching { httpGet("$api&action=get_series") }.getOrDefault("[]") }
            Sextuple(a.await(), b.await(), c.await(), d.await(), e.await(), g.await())
        }

        // Live channels
        val liveList = mutableListOf<MediaItem>()
        runCatching {
            val arr = JSONArray(liveRaw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("stream_id")
                val name = o.optString("name", "Channel ${i + 1}")
                val catId = categoryIds(o).firstOrNull().orEmpty()
                val icon = o.optString("stream_icon")
                liveList.add(
                    MediaItem(
                        id = "live_$id",
                        title = name,
                        category = categoryIds(o).mapNotNull { liveCatMap[it] }.distinct().joinToString(" / ").ifBlank { "General" },
                        streamUrl = "$base/live/$user/$pass/$id.m3u8",
                        logoUrl = icon,
                        type = MediaType.LIVE,
                        channelNumber = i + 1
                    )
                )
            }
        }

        // Movies (VOD)
        val movies = mutableListOf<MediaItem>()
        runCatching {
            val arr = JSONArray(vodRaw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("stream_id")
                val ext = o.optString("container_extension", "mp4").ifBlank { "mp4" }
                val catId = o.optString("category_id")
                movies.add(
                    MediaItem(
                        id = "vod_$id",
                        title = o.optString("name", "Movie"),
                        category = vodCatMap[catId] ?: "Movies",
                        streamUrl = "$base/movie/$user/$pass/$id.$ext",
                        logoUrl = o.optString("stream_icon"),
                        type = MediaType.MOVIE,
                        rating = o.optString("rating"),
                        year = o.optString("added").take(4)
                    )
                )
            }
        }

        // Series
        val series = mutableListOf<MediaItem>()
        runCatching {
            val arr = JSONArray(seriesRaw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("series_id")
                val catId = o.optString("category_id")
                series.add(
                    MediaItem(
                        id = "series_$id",
                        seriesId = id,
                        title = o.optString("name", "Series"),
                        category = seriesCatMap[catId] ?: "Series",
                        streamUrl = "",
                        logoUrl = o.optString("cover"),
                        type = MediaType.SERIES,
                        rating = o.optString("rating"),
                        plot = o.optString("plot"),
                        year = o.optString("releaseDate").take(4)
                    )
                )
            }
        }

        if (liveList.isEmpty() && movies.isEmpty() && series.isEmpty()) {
            error("Empty playlist or invalid credentials")
        }

        return CachedCatalog(
            playlistId = config.id,
            liveCategories = liveCatMap.values.distinct(),
            liveChannels = liveList,
            movies = movies,
            series = series
        )
    }

    suspend fun fetchSeriesEpisodes(config: PlaylistConfig, seriesId: String): Result<List<SeriesEpisode>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (config.type == PlaylistType.DEMO) {
                    return@runCatching demoEpisodes(seriesId)
                }
                val base = normalizeServer(config.serverUrl)
                val user = URLEncoder.encode(config.username.trim(), "UTF-8")
                val pass = URLEncoder.encode(config.password.trim(), "UTF-8")
                val raw = httpGet("$base/player_api.php?username=$user&password=$pass&action=get_series_info&series_id=$seriesId")
                val obj = JSONObject(raw)
                val epsObj = obj.optJSONObject("episodes") ?: return@runCatching emptyList()
                val result = mutableListOf<SeriesEpisode>()
                val keys = epsObj.keys()
                while (keys.hasNext()) {
                    val seasonKey = keys.next()
                    val seasonNum = seasonKey.toIntOrNull() ?: 1
                    val arr = epsObj.optJSONArray(seasonKey) ?: continue
                    for (i in 0 until arr.length()) {
                        val e = arr.getJSONObject(i)
                        val epId = e.optString("id")
                        val ext = e.optString("container_extension", "mp4").ifBlank { "mp4" }
                        val info = e.optJSONObject("info")
                        result.add(
                            SeriesEpisode(
                                id = epId,
                                season = seasonNum,
                                episodeNum = e.optInt("episode_num", i + 1),
                                title = e.optString("title", "Episode ${i + 1}"),
                                streamUrl = "$base/series/$user/$pass/$epId.$ext",
                                coverUrl = info?.optString("movie_image").orEmpty(),
                                duration = info?.optString("duration").orEmpty()
                            )
                        )
                    }
                }
                result.sortedWith(compareBy({ it.season }, { it.episodeNum }))
            }
        }

    private fun fetchCategoryMap(url: String): Map<String, String> = runCatching {
        val map = mutableMapOf<String, String>()
        val arr = JSONArray(httpGet(url))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            map[o.optString("category_id")] = o.optString("category_name", "General")
        }
        map
    }.getOrDefault(emptyMap())

    private fun parseM3uFromUrl(playlistId: String, url: String): CachedCatalog {
        val body = httpGet(url.trim())
        val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val live = mutableListOf<MediaItem>()
        val movies = mutableListOf<MediaItem>()
        val series = mutableListOf<MediaItem>()

        var pendingTitle = ""
        var pendingGroup = "General"
        var pendingLogo = ""
        var idx = 0

        for (line in lines) {
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                pendingLogo = extractAttr(line, "tvg-logo")
                pendingGroup = extractAttr(line, "group-title").ifBlank { "General" }
                pendingTitle = line.substringAfterLast(",").trim().ifBlank { "Stream ${idx + 1}" }
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                idx++
                val lowerUrl = line.lowercase()
                val lowerGroup = pendingGroup.lowercase()
                val isMovie = lowerUrl.contains("/movie/") || lowerGroup.contains("movie") ||
                    lowerGroup.contains("vod") || lowerGroup.contains("أفلام") || lowerGroup.contains("افلام")
                val isSeries = lowerUrl.contains("/series/") || lowerGroup.contains("series") ||
                    lowerGroup.contains("مسلسل")

                val item = MediaItem(
                    id = "m3u_$idx",
                    title = pendingTitle.ifBlank { "Channel $idx" },
                    category = pendingGroup,
                    streamUrl = line,
                    logoUrl = pendingLogo,
                    type = when {
                        isSeries -> MediaType.SERIES
                        isMovie -> MediaType.MOVIE
                        else -> MediaType.LIVE
                    },
                    channelNumber = idx
                )
                when (item.type) {
                    MediaType.MOVIE -> movies.add(item)
                    MediaType.SERIES -> series.add(item)
                    else -> live.add(item)
                }
                pendingTitle = ""
                pendingGroup = "General"
                pendingLogo = ""
            }
        }

        if (live.isEmpty() && movies.isEmpty() && series.isEmpty()) {
            error("No valid streams found in M3U playlist")
        }

        return CachedCatalog(playlistId, live.map { it.category }.distinct(), live, movies, series)
    }

    private fun extractAttr(extinf: String, key: String): String {
        val pattern = Regex("""$key="([^"]*)"""", RegexOption.IGNORE_CASE)
        return pattern.find(extinf)?.groupValues?.getOrNull(1).orEmpty()
    }

    fun demoCatalog(playlistId: String): CachedCatalog {
        val sampleHls = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        val sampleMp4 = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        val sampleMp4Alt = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"

        return CachedCatalog(
            playlistId = playlistId,
            liveCategories = listOf("الأفلام / Movies","الرياضة / Sports","الأخبار / News","الوثائقية / Docs"),
            liveChannels = listOf(
                MediaItem("d1", "Demo Cinema 4K", "الأفلام / Movies", sampleHls, type = MediaType.LIVE, channelNumber = 101, nowPlaying = "عرض تجريبي بدقة عالية", nextPlaying = "البرنامج التالي 23:00"),
                MediaItem("d2", "Demo Sport HD", "الرياضة / Sports", sampleHls, type = MediaType.LIVE, channelNumber = 102, nowPlaying = "استوديو تجريبي للبث المباشر", nextPlaying = "ملخص المباريات"),
                MediaItem("d3", "Demo News Live", "الأخبار / News", sampleMp4, type = MediaType.LIVE, channelNumber = 103, nowPlaying = "نشرة الأخبار المباشرة", nextPlaying = "تحليل اقتصادي"),
                MediaItem("d4", "Demo Docs HD", "الوثائقية / Docs", sampleMp4Alt, type = MediaType.LIVE, channelNumber = 104, nowPlaying = "عالم الطبيعة والحياة", nextPlaying = "أسرار الفضاء")
            ),
            movies = listOf(
                MediaItem("m1", "Sintel (Demo 4K)", "Animation", sampleMp4Alt, type = MediaType.MOVIE, rating = "8.6", year = "2024", plot = "فيلم تجريبي للتأكد من جودة مشغل Media3 وتسريع الهاردوير."),
                MediaItem("m2", "Big Buck Bunny", "Animation", sampleMp4, type = MediaType.MOVIE, rating = "8.2", year = "2023", plot = "عرض تجريبي سلس لاختبار التحكم بالريموت وتغيير أبعاد الشاشة.")
            ),
            series = listOf(
                MediaItem("s1", "Demo Series Hub", "Drama", "", seriesId = "demo_s1", type = MediaType.SERIES, rating = "8.9", year = "2026", plot = "مسلسل تجريبي يعرض تقسيم المواسم والحلقات وخاصية استكمال المشاهدة.")
            )
        )
    }

    private fun categoryIds(o: JSONObject): List<String> {
        val v = o.opt("category_id") ?: return emptyList()
        return when (v) {
            is JSONArray -> (0 until v.length()).map { v.optString(it) }.filter { it.isNotBlank() }
            else -> v.toString().split(",").map { it.trim() }.filter { it.isNotBlank() }
        }
    }
    private data class Sextuple<A,B,C,D,E,F>(val a:A,val b:B,val c:C,val d:D,val e:E,val f:F)
    private fun demoEpisodes(seriesId: String): List<SeriesEpisode> {
        val sampleMp4 = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        val sampleMp4Alt = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
        return listOf(
            SeriesEpisode("${seriesId}_e1", 1, 1, "الحلقة 1 • البداية", sampleMp4, duration = "10m"),
            SeriesEpisode("${seriesId}_e2", 1, 2, "الحلقة 2 • الرحلة", sampleMp4Alt, duration = "15m"),
            SeriesEpisode("${seriesId}_e3", 2, 1, "الحلقة 1 • فصل جديد", sampleMp4, duration = "10m")
        )
    }
}
