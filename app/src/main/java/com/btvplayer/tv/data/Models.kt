package com.btvplayer.tv.data

enum class AppLanguage(val code: String) {
    AR("ar"),
    EN("en")
}

enum class PlaylistType {
    XTREAM,
    M3U_URL,
    DEMO
}

data class PlaylistConfig(
    val id: String,
    val name: String,
    val type: PlaylistType,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val lastSyncedMs: Long = 0L
)

data class MediaItem(
    val id: String,
    val title: String,
    val category: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val type: MediaType = MediaType.LIVE,
    val channelNumber: Int = 0,
    val rating: String = "",
    val year: String = "",
    val plot: String = "",
    val seriesId: String = "",
    val nowPlaying: String = "",
    val nextPlaying: String = ""
)

enum class MediaType {
    LIVE,
    MOVIE,
    SERIES,
    EPISODE
}

data class SeriesEpisode(
    val id: String,
    val season: Int,
    val episodeNum: Int,
    val title: String,
    val streamUrl: String,
    val coverUrl: String = "",
    val duration: String = ""
)

data class RadioStation(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val frequency: String,
    val streamUrl: String,
    val descriptionAr: String = "",
    val descriptionEn: String = "",
    val accentHex: String = "#F97316",
    val isCustom: Boolean = false
)

enum class LeagueKey(val espnSlug: String, val footballDataCode: String, val apiFootballId: Int) {
    ALL("", "", 0),
    EGYPT("egy.1", "", 233),
    LALIGA("esp.1", "PD", 140),
    UCL("uefa.champions", "CL", 2),
    AFCON("caf.nations", "", 6)
}

enum class MatchStatus {
    UPCOMING,
    LIVE,
    FINISHED
}

data class MatchItem(
    val id: String,
    val league: LeagueKey,
    val homeTeam: String,
    val awayTeam: String,
    val homeBadge: String = "",
    val awayBadge: String = "",
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val kickoffEpochMs: Long = 0L,
    val displayTime: String = "",
    val status: MatchStatus = MatchStatus.UPCOMING,
    val minuteLabel: String = "",
    val venue: String = "",
    val lastEvent: String = ""
)

data class StandingRow(
    val rank: Int,
    val team: String,
    val played: Int,
    val points: Int
)

enum class AlertKind {
    GOAL,
    REMINDER,
    UPDATE,
    INFO
}

data class DynamicAlert(
    val id: Long = System.currentTimeMillis(),
    val kind: AlertKind,
    val title: String,
    val subtitle: String,
    val badge: String
)

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelogAr: String = "",
    val changelogEn: String = "",
    val sha256: String = ""
)

data class WatchProgress(
    val itemId: String,
    val title: String,
    val streamUrl: String,
    val logoUrl: String,
    val type: MediaType,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.AR,
    val activePlaylistId: String = "",
    val goalPopupEnabled: Boolean = true,
    val reminderSoundEnabled: Boolean = true,
    val hwDecodingEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val radioBackgroundEnabled: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val footballDataApiKey: String = "",
    val apiFootballKey: String = "",
    val updateManifestUrl: String = "https://raw.githubusercontent.com/basset-iptv/B-Tv-Player/main/version.json"
)

data class CachedCatalog(
    val playlistId: String = "",
    val liveCategories: List<String> = emptyList(),
    val liveChannels: List<MediaItem> = emptyList(),
    val movies: List<MediaItem> = emptyList(),
    val series: List<MediaItem> = emptyList()
)
