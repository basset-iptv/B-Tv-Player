package com.btvplayer.tv.data

import com.btvplayer.tv.ui.theme.ThemeKey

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
    EPL("eng.1", "PL", 39),
    LALIGA("esp.1", "PD", 140),
    SERIE_A("ita.1", "SA", 135),
    BUNDESLIGA("ger.1", "BL1", 78),
    LIGUE1("fra.1", "FL1", 61),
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
    val lastEvent: String = "",
    /** True when the fixture comes from the Egypt Cup stage rather than the league. */
    val isCup: Boolean = false
)

/**
 * A match the user picked on the Sports screen. Picks are kept on their own so the home ticker can
 * show a fixture that plays on another day (the Egypt Cup, for example), not only today's list.
 */
data class PickedMatch(
    val id: String,
    val league: LeagueKey,
    val isCup: Boolean = false,
    val homeTeam: String,
    val awayTeam: String,
    val homeBadge: String = "",
    val awayBadge: String = "",
    val kickoffEpochMs: Long = 0L,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val status: MatchStatus = MatchStatus.UPCOMING,
    val minuteLabel: String = "",
    val displayTime: String = ""
) {
    fun toMatchItem(): MatchItem = MatchItem(
        id = id,
        league = league,
        homeTeam = homeTeam,
        awayTeam = awayTeam,
        homeBadge = homeBadge,
        awayBadge = awayBadge,
        homeScore = homeScore,
        awayScore = awayScore,
        kickoffEpochMs = kickoffEpochMs,
        displayTime = displayTime,
        status = status,
        minuteLabel = minuteLabel,
        isCup = isCup
    )
}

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
    val updateManifestUrl: String = "https://raw.githubusercontent.com/basset-iptv/B-Tv-Player/main/version.json",
    // v1.4.0 additions (all defaulted, so stored settings from older versions keep working)
    val videoQuality: VideoQuality = VideoQuality.AUTO,
    val dataSaverEnabled: Boolean = false,
    val weatherCityId: String = "cairo",
    val preferredLeagues: List<LeagueKey> = listOf(LeagueKey.EGYPT, LeagueKey.UCL),
    val launchOnBoot: Boolean = false,
    val pinnedChannelIds: List<String> = emptyList(),
    val dataMonthBytes: Long = 0L,
    val dataMonthKey: String = "",
    val dataLastTotalBytes: Long = 0L,
    // v1.5.0 additions (defaulted, so settings stored by older versions keep working)
    val homeSectionOrder: List<HomeSection> = HomeSection.defaultOrder,
    val hiddenHomeSections: List<HomeSection> = emptyList(),
    val bufferPreset: BufferPreset = BufferPreset.MEDIUM,
    // v1.6.0 additions
    val theme: ThemeKey = ThemeKey.default,
    // v1.6.1 additions: which match events notify
    val notifyKickoff: Boolean = true,
    val notifyGoal: Boolean = true,
    val notifyPenalty: Boolean = true,
    val notifyFullTime: Boolean = true,
    // v1.7.6: warm dim layer after 8pm and before 6am
    val autoNightMode: Boolean = false
)

/** Blocks on the home screen that the user can show, hide and reorder from Settings. */
enum class HomeSection(val labelAr: String, val labelEn: String) {
    HERO("البطاقة الرئيسية", "Hero card"),
    QUICK("الوصول السريع", "Quick access"),
    TONIGHT("سهرة اليوم", "Tonight"),
    CONTINUE("متابعة المشاهدة", "Continue watching");

    companion object {
        val defaultOrder: List<HomeSection> = listOf(HERO, QUICK, TONIGHT, CONTINUE)
    }
}

/** ExoPlayer buffer presets, used by the playback settings. */
enum class BufferPreset(
    val labelAr: String,
    val labelEn: String,
    val minBufferMs: Int,
    val playbackMs: Int,
    val afterRebufferMs: Int,
    val maxBufferMs: Int
) {
    SMALL("سريع", "Fast start", 15_000, 1_500, 2_500, 30_000),
    MEDIUM("متوازن", "Balanced", 30_000, 2_500, 5_000, 60_000),
    LARGE("ثابت", "Steady", 60_000, 5_000, 10_000, 120_000)
}

enum class VideoQuality(val labelAr: String, val labelEn: String, val maxHeight: Int, val maxBitrate: Int) {
    AUTO("تلقائي", "Auto", 0, 0),
    SD("SD 720p", "SD 720p", 720, 2_000_000),
    HD("HD 1080p", "HD 1080p", 1080, 8_000_000),
    UHD("4K", "4K", 2160, 30_000_000)
}

data class WeatherCity(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double
)

data class WeatherInfo(
    val cityId: String,
    val tempC: Double,
    val weatherCode: Int,
    val isDay: Boolean = true,
    val descriptionAr: String = "",
    val descriptionEn: String = ""
)

data class PrayerTimes(
    val cityId: String,
    val fajr: String = "",
    val sunrise: String = "",
    val dhuhr: String = "",
    val asr: String = "",
    val maghrib: String = "",
    val isha: String = "",
    val hijriDate: String = ""
)

data class DataUsageInfo(
    val monthBytes: Long,
    val sessionBytes: Long,
    val monthLabel: String
)

data class SpeedTestResult(
    val downMbps: Double,
    val bytes: Long,
    val seconds: Double
)

data class CachedCatalog(
    val playlistId: String = "",
    val liveCategories: List<String> = emptyList(),
    val liveChannels: List<MediaItem> = emptyList(),
    val movies: List<MediaItem> = emptyList(),
    val series: List<MediaItem> = emptyList()
)
