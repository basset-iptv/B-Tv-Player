package com.btvplayer.tv.youtube

import kotlinx.coroutines.Dispatchers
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
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private const val BASE = "https://www.youtube.com/youtubei/v1/"
    private const val CLIENT_VERSION = "19.09.37"
    private const val UA =
        "com.google.android.youtube/19.09.37 (Linux; U; Android 11) gzip"

    private fun clientContext(): JSONObject = JSONObject()
        .put("client", JSONObject()
            .put("clientName", "ANDROID")
            .put("clientVersion", CLIENT_VERSION)
            .put("androidSdkVersion", 30)
            .put("hl", "en")
            .put("gl", "US"))

    private fun post(endpoint: String, body: JSONObject): JSONObject {
        val request = Request.Builder()
            .url(BASE + endpoint + "?prettyPrint=false")
            .header("User-Agent", UA)
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(json))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("YouTube answered ${response.code}")
            }
            return JSONObject(text)
        }
    }

    // ---------------- feeds ----------------

    suspend fun home(): List<YtVideo> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("context", clientContext())
            .put("browseId", "FEtrending")
        videos(post("browse", body)).ifEmpty {
            videos(post("browse", JSONObject().put("context", clientContext()).put("browseId", "FEwhat_to_watch")))
        }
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
            throw IllegalStateException(reason.ifBlank { "This video is not playable ($status)" })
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
