package com.btvplayer.tv.data

import android.content.Context
import com.btvplayer.tv.ui.theme.ThemeKey
import com.btvplayer.tv.youtube.YtChannel
import com.btvplayer.tv.youtube.YtVideo
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

class LocalStore(private val context: Context) {
    private val gson = Gson()
    private val prefs = context.getSharedPreferences("btv_player_prefs", Context.MODE_PRIVATE)
    private val catalogFile = File(context.filesDir, "catalog_cache.json")

    fun loadSettings(): AppSettings {
        val raw = prefs.getString("settings_json", null) ?: return AppSettings()
        return runCatching { gson.fromJson(raw, AppSettings::class.java) }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit().putString("settings_json", gson.toJson(settings)).apply()
    }

    /**
     * The theme is also kept on its own plain string key. It is read before the first frame is
     * drawn, and it does not depend on the big settings JSON parsing successfully, so the picked
     * theme always survives a restart.
     */
    fun loadTheme(): ThemeKey {
        val raw = prefs.getString("theme_key", null) ?: return ThemeKey.default
        return ThemeKey.values().firstOrNull { it.name == raw } ?: ThemeKey.default
    }

    fun saveTheme(theme: ThemeKey) {
        prefs.edit().putString("theme_key", theme.name).commit()
    }

    fun loadPlaylists(): List<PlaylistConfig> {
        val raw = prefs.getString("playlists_json", null) ?: return emptyList()
        val type = object : TypeToken<List<PlaylistConfig>>() {}.type
        return runCatching { gson.fromJson<List<PlaylistConfig>>(raw, type) }.getOrDefault(emptyList())
    }

    fun savePlaylists(list: List<PlaylistConfig>) {
        prefs.edit().putString("playlists_json", gson.toJson(list)).apply()
    }

    fun loadFavorites(): Set<String> {
        return prefs.getStringSet("favorite_ids", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFavorites(ids: Set<String>) {
        prefs.edit().putStringSet("favorite_ids", ids).apply()
    }

    fun loadReminders(): Set<String> {
        return prefs.getStringSet("match_reminders", emptySet())?.toSet() ?: emptySet()
    }

    fun saveReminders(ids: Set<String>) {
        prefs.edit().putStringSet("match_reminders", ids).apply()
    }

    fun loadPickedMatches(): List<PickedMatch> {
        val raw = prefs.getString("picked_matches_json", null) ?: return emptyList()
        val type = object : TypeToken<List<PickedMatch>>() {}.type
        return runCatching { gson.fromJson<List<PickedMatch>>(raw, type) }.getOrDefault(emptyList())
    }

    fun savePickedMatches(list: List<PickedMatch>) {
        prefs.edit().putString("picked_matches_json", gson.toJson(list.take(20))).apply()
    }

    fun loadCustomStations(): List<RadioStation> {
        val raw = prefs.getString("custom_radio_json", null) ?: return emptyList()
        val type = object : TypeToken<List<RadioStation>>() {}.type
        return runCatching { gson.fromJson<List<RadioStation>>(raw, type) }.getOrDefault(emptyList())
    }

    fun saveCustomStations(list: List<RadioStation>) {
        prefs.edit().putString("custom_radio_json", gson.toJson(list)).apply()
    }

    /**
     * What he actually watches and when, as counts per six-hour band ("2|item-id"). Continue-watching
     * uses it to put the things he usually opens at this time of day first.
     */
    fun loadWatchHabits(): Map<String, Int> {
        val raw = prefs.getString("watch_habits_json", null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Int>>() {}.type
        return runCatching { gson.fromJson<Map<String, Int>>(raw, type) }.getOrDefault(emptyMap())
    }

    fun recordWatch(itemId: String, band: Int) {
        if (itemId.isBlank()) return
        val habits = loadWatchHabits().toMutableMap()
        val key = "$band|$itemId"
        habits[key] = (habits[key] ?: 0) + 1
        prefs.edit().putString("watch_habits_json", gson.toJson(habits)).apply()
    }

    fun loadWatchHistory(): List<WatchProgress> {
        val raw = prefs.getString("watch_history_json", null) ?: return emptyList()
        val type = object : TypeToken<List<WatchProgress>>() {}.type
        return runCatching { gson.fromJson<List<WatchProgress>>(raw, type) }.getOrDefault(emptyList())
    }

    fun saveWatchHistory(list: List<WatchProgress>) {
        prefs.edit().putString("watch_history_json", gson.toJson(list.take(30))).apply()
    }

    fun saveCatalog(catalog: CachedCatalog) {
        runCatching {
            val tmp = File(context.filesDir, "catalog_cache.tmp")
            tmp.writeText(gson.toJson(catalog))
            if (catalogFile.exists()) catalogFile.delete()
            tmp.renameTo(catalogFile)
        }
    }

    fun loadCatalog(): CachedCatalog? {
        if (!catalogFile.exists()) return null
        return runCatching {
            gson.fromJson(catalogFile.readText(), CachedCatalog::class.java)
        }.getOrNull()
    }

    // ---- YouTube section: local history, followed channels, Google sign-in tokens ----

    fun loadYtHistory(): List<YtVideo> {
        val raw = prefs.getString("yt_history_json", null) ?: return emptyList()
        val type = object : TypeToken<List<YtVideo>>() {}.type
        return runCatching { gson.fromJson<List<YtVideo>>(raw, type) }.getOrDefault(emptyList())
    }

    fun recordYtHistory(video: YtVideo) {
        val updated = (listOf(video) + loadYtHistory().filterNot { it.id == video.id }).take(60)
        prefs.edit().putString("yt_history_json", gson.toJson(updated)).apply()
    }

    fun clearYtHistory() {
        prefs.edit().remove("yt_history_json").apply()
    }

    fun loadYtFollowed(): List<YtChannel> {
        val raw = prefs.getString("yt_followed_json", null) ?: return emptyList()
        val type = object : TypeToken<List<YtChannel>>() {}.type
        return runCatching { gson.fromJson<List<YtChannel>>(raw, type) }.getOrDefault(emptyList())
    }

    fun saveYtFollowed(list: List<YtChannel>) {
        prefs.edit().putString("yt_followed_json", gson.toJson(list.take(100))).apply()
    }

    fun loadYtTokens(): Triple<String, String, Long> = Triple(
        prefs.getString("yt_access_token", "").orEmpty(),
        prefs.getString("yt_refresh_token", "").orEmpty(),
        prefs.getLong("yt_token_expires_ms", 0L)
    )

    fun saveYtTokens(accessToken: String, refreshToken: String, expiresAtMs: Long) {
        prefs.edit()
            .putString("yt_access_token", accessToken)
            .putString("yt_refresh_token", refreshToken)
            .putLong("yt_token_expires_ms", expiresAtMs)
            .apply()
    }

    fun clearYtTokens() {
        prefs.edit()
            .remove("yt_access_token")
            .remove("yt_refresh_token")
            .remove("yt_token_expires_ms")
            .apply()
    }

    fun clearCatalog() {
        runCatching { if (catalogFile.exists()) catalogFile.delete() }
    }
}
