package com.btvplayer.tv.youtube

import com.btvplayer.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Google OAuth 2.0 device flow (the QR sign-in TVs use) + YouTube Data API reads. */
object YouTubeAuth {
    val configured: Boolean
        get() = BuildConfig.YT_OAUTH_CLIENT_ID.isNotBlank() && BuildConfig.YT_OAUTH_CLIENT_SECRET.isNotBlank()

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUrl: String,
        val verificationUrlComplete: String,
        val intervalSeconds: Int,
        val expiresInSeconds: Int
    )

    data class Tokens(val accessToken: String, val refreshToken: String, val expiresAtMs: Long)

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun postForm(url: String, form: FormBody): Pair<Int, JSONObject> {
        val request = Request.Builder().url(url).post(form).build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            return response.code to runCatching { JSONObject(text) }.getOrDefault(JSONObject())
        }
    }

    suspend fun requestDeviceCode(): DeviceCode = withContext(Dispatchers.IO) {
        check(configured) { "Google OAuth client is not configured in this build" }
        val form = FormBody.Builder()
            .add("client_id", BuildConfig.YT_OAUTH_CLIENT_ID)
            .add("scope", "https://www.googleapis.com/auth/youtube.readonly")
            .build()
        val (code, json) = postForm("https://oauth2.googleapis.com/device/code", form)
        if (code !in 200..299) throw IllegalStateException("Google answered $code")
        DeviceCode(
            deviceCode = json.optString("device_code"),
            userCode = json.optString("user_code"),
            verificationUrl = json.optString("verification_url", "https://www.google.com/device"),
            verificationUrlComplete = json.optString("verification_url_complete")
                .ifBlank { json.optString("verification_url", "https://www.google.com/device") },
            intervalSeconds = json.optInt("interval", 5).coerceAtLeast(1),
            expiresInSeconds = json.optInt("expires_in", 1800)
        )
    }

    /** Polls until the user approves on the phone, the code expires, or access is denied. */
    suspend fun pollForTokens(device: DeviceCode): Tokens = withContext(Dispatchers.IO) {
        var interval = device.intervalSeconds
        val deadline = System.currentTimeMillis() + device.expiresInSeconds * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            val form = FormBody.Builder()
                .add("client_id", BuildConfig.YT_OAUTH_CLIENT_ID)
                .add("client_secret", BuildConfig.YT_OAUTH_CLIENT_SECRET)
                .add("device_code", device.deviceCode)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .build()
            val (code, json) = postForm("https://oauth2.googleapis.com/token", form)
            if (code in 200..299 && json.optString("access_token").isNotBlank()) {
                return@withContext Tokens(
                    accessToken = json.optString("access_token"),
                    refreshToken = json.optString("refresh_token"),
                    expiresAtMs = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000L
                )
            }
            when (json.optString("error")) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5
                "access_denied" -> throw IllegalStateException("Sign-in was denied")
                "expired_token" -> throw IllegalStateException("The code expired, try again")
                else -> throw IllegalStateException(json.optString("error", "Google answered $code"))
            }
        }
        throw IllegalStateException("The code expired, try again")
    }

    suspend fun refresh(refreshToken: String): Tokens = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("client_id", BuildConfig.YT_OAUTH_CLIENT_ID)
            .add("client_secret", BuildConfig.YT_OAUTH_CLIENT_SECRET)
            .add("refresh_token", refreshToken)
            .add("grant_type", "refresh_token")
            .build()
        val (code, json) = postForm("https://oauth2.googleapis.com/token", form)
        if (code !in 200..299) throw IllegalStateException("Google answered $code")
        Tokens(
            accessToken = json.optString("access_token"),
            refreshToken = json.optString("refresh_token").ifBlank { refreshToken },
            expiresAtMs = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000L
        )
    }

    private fun getJson(url: String, accessToken: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("YouTube answered ${response.code}")
            return JSONObject(text)
        }
    }

    suspend fun myChannel(accessToken: String): YtChannel? = withContext(Dispatchers.IO) {
        val json = getJson(
            "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&mine=true",
            accessToken
        )
        val item = json.optJSONArray("items")?.optJSONObject(0) ?: return@withContext null
        val snippet = item.optJSONObject("snippet")
        YtChannel(
            id = item.optString("id"),
            name = snippet?.optString("title").orEmpty(),
            avatar = snippet?.optJSONObject("thumbnails")?.optJSONObject("high")?.optString("url").orEmpty(),
            subscribers = item.optJSONObject("statistics")?.optString("subscriberCount").orEmpty()
        )
    }

    suspend fun subscriptions(accessToken: String): List<YtChannel> = withContext(Dispatchers.IO) {
        val out = mutableListOf<YtChannel>()
        var pageToken = ""
        do {
            val url = "https://www.googleapis.com/youtube/v3/subscriptions" +
                "?part=snippet&mine=true&maxResults=50&order=alphabetical" +
                if (pageToken.isNotBlank()) "&pageToken=$pageToken" else ""
            val json = getJson(url, accessToken)
            val items = json.optJSONArray("items")
            if (items != null) {
                for (i in 0 until items.length()) {
                    val snippet = items.optJSONObject(i)?.optJSONObject("snippet") ?: continue
                    val channelId = snippet.optJSONObject("resourceId")?.optString("channelId").orEmpty()
                    if (channelId.isBlank()) continue
                    out.add(
                        YtChannel(
                            id = channelId,
                            name = snippet.optString("title"),
                            avatar = snippet.optJSONObject("thumbnails")?.optJSONObject("high")
                                ?.optString("url").orEmpty()
                        )
                    )
                }
            }
            pageToken = json.optString("nextPageToken")
        } while (pageToken.isNotBlank() && out.size < 200)
        out
    }
}
