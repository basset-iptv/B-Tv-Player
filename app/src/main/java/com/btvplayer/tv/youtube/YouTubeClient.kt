package com.btvplayer.tv.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** A video as it appears in a feed, a search result or a channel page. */
data class YtVideo(
    val id: String,
    val title: String,
    val channel: String = "",
    val channelId: String = "",
    val thumbnail: String = "",
    val duration: String = "",
    val meta: String = ""
)

data class YtChannel(val id: String, val name: String, val avatar: String = "", val subscribers: String = "")

/**
 * Our own YouTube client. The endpoints are the public InnerTube ones the TV clients use; nothing
 * here is copied from another project. Every call is a single POST, and every response is walked
 * generically for the renderers we care about, so a shape change on one screen does not break the
 * others.
 */
object YouTubeClient {

    private val json = "application/json; charset=utf-8".toMediaType()

    // The web client is the one that answers reliably; keeping its cookies and visitor id makes the
    // box look like a browser session instead of a fresh client on every call, which is what
    // YouTube's bot check reacts to.
    private const val CLIENT_NAME = "1"
    private const val CLIENT_VERSION = "2.20241126.01.00"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    @Volatile
    private var visitorId: String = ""

    private val cookies = java.util.concurrent.ConcurrentHashMap<String, MutableList<okhttp3.Cookie>>()

    private val cookieJar = object : okhttp3.CookieJar {
        override fun saveFromResponse(url: okhttp3.HttpUrl, cookieList: List<okhttp3.Cookie>) {
            val list = cookies.getOrPut(url.host) { mutableListOf() }
            cookieList.forEach { new ->
                list.removeAll { it.name == new.name }
                list.add(new)
            }
        }

        override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> =
            cookies[url.host]?.filter { it.matches(url) } ?: emptyList()
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .cookieJar(cookieJar)
        .build()

    private const val BASE = "https://www.youtube.com/youtubei/v1/"

    private fun clientContext(): JSONObject = JSONObject()
        .put("client", JSONObject()
            .put("clientName", "WEB")
            .put("clientVersion", CLIENT_VERSION)
            .put("hl", "en")
            .put("gl", "US")
            .apply { if (visitorId.isNotBlank()) put("visitorData", visitorId) })

    private fun post(endpoint: String, body: JSONObject): JSONObject {
        val builder = Request.Builder()
            .url(BASE + endpoint + "?prettyPrint=false")
            .header("User-Agent", UA)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", CLIENT_NAME)
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .post(body.toString().toRequestBody(json))
        if (visitorId.isNotBlank()) builder.header("X-Goog-Visitor-Id", visitorId)
        http.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("YouTube answered ${response.code}")
            }
            val parsed = JSONObject(text)
            parsed.optJSONObject("responseContext")?.optString("visitorData")
                ?.takeIf { it.isNotBlank() }
                ?.let { visitorId = it }
            return parsed
        }
    }

    // ---------------- feeds ----------------

    /**
     * The grid the section opens on.
     *
     * YouTube stopped serving a home or trending feed to a signed-out client: FEtrending now answers
     * 400 "invalid argument" and FEwhat_to_watch answers 200 with an empty "start watching" page, so
     * the old call threw on the first one and the section showed an error instead of videos. The grid
     * is built from a few searches and merged, which is real content he can watch, and a single
     * failing query no longer takes the whole screen down.
     */
    suspend fun home(): List<YtVideo> = withContext(Dispatchers.IO) {
        val queries = listOf("trending today", "أهداف المباريات", "موسيقى جديدة", "movie trailers")
        val attempts = coroutineScope {
            queries.map { q -> async { runCatching { search(q) } } }.awaitAll()
        }
        val lists = attempts.mapNotNull { it.getOrNull() }.filter { it.isNotEmpty() }
        if (lists.isEmpty()) {
            val reason = attempts.firstNotNullOfOrNull { it.exceptionOrNull()?.message }
            throw IllegalStateException(reason ?: "YouTube did not answer")
        }
        // Round-robin so one query cannot fill the whole grid with a single subject.
        val merged = LinkedHashMap<String, YtVideo>()
        var index = 0
        while (merged.size < HOME_LIMIT && lists.any { it.size > index }) {
            lists.forEach { list ->
                if (list.size > index) {
                    val video = list[index]
                    if (!merged.containsKey(video.id)) merged[video.id] = video
                }
            }
            index++
        }
        merged.values.toList()
    }

    private const val HOME_LIMIT = 24

    /** Football tab: real searches, merged round-robin like Home. */
    suspend fun football(): List<YtVideo> = withContext(Dispatchers.IO) {
        val queries = listOf("أهداف مباريات اليوم", "ملخص مباراة", "football highlights today", "الدوري المصري أهداف")
        val attempts = coroutineScope {
            queries.map { q -> async { runCatching { search(q) } } }.awaitAll()
        }
        val lists = attempts.mapNotNull { it.getOrNull() }.filter { it.isNotEmpty() }
        if (lists.isEmpty()) {
            val reason = attempts.firstNotNullOfOrNull { it.exceptionOrNull()?.message }
            throw IllegalStateException(reason ?: "YouTube did not answer")
        }
        val merged = LinkedHashMap<String, YtVideo>()
        var index = 0
        while (merged.size < HOME_LIMIT && lists.any { it.size > index }) {
            lists.forEach { list ->
                if (list.size > index) {
                    val video = list[index]
                    if (!merged.containsKey(video.id)) merged[video.id] = video
                }
            }
            index++
        }
        merged.values.toList()
    }

    /** Latest videos from several channels (Subscriptions tab), newest channels first. */
    suspend fun channelsVideos(channelIds: List<String>): List<YtVideo> = withContext(Dispatchers.IO) {
        val attempts = coroutineScope {
            channelIds.take(12).map { id -> async { runCatching { channel(id).second } } }.awaitAll()
        }
        val merged = LinkedHashMap<String, YtVideo>()
        attempts.mapNotNull { it.getOrNull() }.forEach { list ->
            list.take(6).forEach { video -> if (!merged.containsKey(video.id)) merged[video.id] = video }
        }
        merged.values.toList()
    }

    suspend fun search(query: String): List<YtVideo> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("context", clientContext())
            .put("query", query)
        videos(post("search", body))
    }

    suspend fun channel(channelId: String): Pair<YtChannel?, List<YtVideo>> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("context", clientContext())
            .put("browseId", channelId)
        val root = post("browse", body)
        var found: YtChannel? = null
        walk(root) { obj ->
            val header = obj.optJSONObject("channelMetadataRenderer") ?: obj.optJSONObject("pageHeaderRenderer")
            if (found == null && header != null) {
                val id = header.optString("externalId").ifBlank { channelId }
                val name = header.optString("title")
                val avatar = header.optJSONObject("avatar")
                    ?.optJSONObject("thumbnails")
                    ?.let { pickThumb(it) }.orEmpty()
                if (name.isNotBlank()) found = YtChannel(id, name, avatar)
            }
        }
        found to videos(root)
    }

    // ---------------- playback ----------------

    /**
     * The playable URLs for a video, best first. YouTube serves separate audio and video streams for
     * most videos; a muxed stream (one URL with both) is preferred because our player plays one URL.
     * The list is returned so the caller can fall back if the first one fails.
     */
    suspend fun streams(videoId: String): List<String> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("context", clientContext())
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
        val root = post("player", body)
        val status = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
        if (status.isNotEmpty() && status != "OK") {
            val reason = root.optJSONObject("playabilityStatus")?.optString("reason").orEmpty()
            throw IllegalStateException(
                if (reason.isBlank()) "YouTube refused this video ($status)" else reason
            )
        }
        val streaming = root.optJSONObject("streamingData")
            ?: throw IllegalStateException("No stream for this video")
        val muxed = mutableListOf<Pair<Int, String>>()
        val videoOnly = mutableListOf<Pair<Int, String>>()
        fun collect(array: JSONArray?, muxedTarget: Boolean) {
            if (array == null) return
            for (i in 0 until array.length()) {
                val f = array.optJSONObject(i) ?: continue
                val url = f.optString("url").ifBlank {
                    // Ciphered URLs need a signature solver; report instead of pretending.
                    ""
                }
                if (url.isBlank()) continue
                val mime = f.optString("mimeType")
                if (!mime.contains("mp4")) continue
                val height = f.optInt("height")
                val bitrate = f.optInt("bitrate")
                if (muxedTarget) muxed.add(height * 1000 + bitrate / 1000 to url)
                else videoOnly.add(height * 1000 + bitrate / 1000 to url)
            }
        }
        collect(streaming.optJSONArray("formats"), true)
        collect(streaming.optJSONArray("adaptiveFormats"), false)
        val ordered = muxed.sortedByDescending { it.first }.map { it.second } +
            videoOnly.sortedByDescending { it.first }.map { it.second }
        if (ordered.isEmpty()) throw IllegalStateException("YouTube gave no playable stream")
        ordered.distinct()
    }

    // ---------------- parsing ----------------

    private fun walk(node: Any?, visit: (JSONObject) -> Unit) {
        when (node) {
            is JSONObject -> {
                visit(node)
                node.keys().forEach { key -> walk(node.opt(key), visit) }
            }
            is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i), visit)
        }
    }

    private fun pickThumb(thumbnails: JSONObject): String {
        val array = thumbnails.optJSONArray("thumbnails") ?: thumbnails.optJSONArray("sources") ?: return ""
        var best = ""
        for (i in 0 until array.length()) {
            val url = array.optJSONObject(i)?.optString("url").orEmpty()
            if (url.isNotBlank()) best = url
        }
        return best
    }

    private fun textOf(node: JSONObject?): String {
        if (node == null) return ""
        node.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = node.optJSONArray("runs") ?: return ""
        val builder = StringBuilder()
        for (i in 0 until runs.length()) {
            builder.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return builder.toString()
    }

    private fun videos(root: JSONObject): List<YtVideo> {
        val out = LinkedHashMap<String, YtVideo>()
        walk(root) { obj ->
            val renderer = obj.optJSONObject("videoRenderer")
                ?: obj.optJSONObject("gridVideoRenderer")
                ?: obj.optJSONObject("compactVideoRenderer")
                ?: obj.optJSONObject("reelItemRenderer")
                ?: return@walk
            val id = renderer.optString("videoId")
            if (id.isBlank() || out.containsKey(id)) return@walk
            val title = textOf(renderer.optJSONObject("title"))
                .ifBlank { renderer.optString("headline") }
                .ifBlank { "Untitled" }
            val owner = renderer.optJSONObject("ownerText")
                ?: renderer.optJSONObject("longBylineText")
                ?: renderer.optJSONObject("shortBylineText")
            val channel = textOf(owner)
            val channelId = owner?.optJSONArray("runs")?.optJSONObject(0)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId").orEmpty()
            val thumbnail = renderer.optJSONObject("thumbnail")?.let { pickThumb(it) }.orEmpty()
            val duration = textOf(renderer.optJSONObject("lengthText"))
                .ifBlank { renderer.optString("lengthText") }
            val views = textOf(renderer.optJSONObject("viewCountText"))
            val published = textOf(renderer.optJSONObject("publishedTimeText"))
            val meta = listOf(views, published).filter { it.isNotBlank() }.joinToString(" · ")
            out[id] = YtVideo(id, title, channel, channelId, thumbnail, duration, meta)
        }
        return out.values.toList()
    }
}
