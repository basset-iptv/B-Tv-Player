package com.btvplayer.tv

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import com.btvplayer.tv.alerts.AlertBus
import com.btvplayer.tv.alerts.ReminderScheduler
import com.btvplayer.tv.alerts.AlertSound
import com.btvplayer.tv.alerts.SportsNotifier
import com.btvplayer.tv.data.AlertKind
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.AppSettings
import com.btvplayer.tv.data.CacheManager
import com.btvplayer.tv.data.CachedCatalog
import com.btvplayer.tv.data.DataUsageInfo
import com.btvplayer.tv.data.ExtrasRepository
import com.btvplayer.tv.data.PrayerTimes
import com.btvplayer.tv.data.SpeedTestResult
import com.btvplayer.tv.data.VideoQuality
import com.btvplayer.tv.data.VoiceCommand
import com.btvplayer.tv.data.VoiceCommandParser
import com.btvplayer.tv.data.WeatherInfo
import com.btvplayer.tv.data.DynamicAlert
import com.btvplayer.tv.data.IptvRepository
import com.btvplayer.tv.data.LeagueKey
import com.btvplayer.tv.data.LocalStore
import com.btvplayer.tv.data.MatchItem
import com.btvplayer.tv.data.MatchStatus
import com.btvplayer.tv.data.MediaItem
import com.btvplayer.tv.data.MediaType
import com.btvplayer.tv.data.PickedMatch
import com.btvplayer.tv.data.PlaylistConfig
import com.btvplayer.tv.data.PlaylistType
import com.btvplayer.tv.data.RadioRepository
import com.btvplayer.tv.data.RadioStation
import com.btvplayer.tv.data.SportsRepository
import com.btvplayer.tv.data.UpdateInfo
import com.btvplayer.tv.data.UpdateRepository
import com.btvplayer.tv.data.WatchProgress
import com.btvplayer.tv.player.FullscreenKeyRouter
import com.btvplayer.tv.player.TvPlayerManager
import com.btvplayer.tv.ui.components.DataUsagePopup
import com.btvplayer.tv.ui.components.DynamicIslandOverlay
import com.btvplayer.tv.ui.components.BootStartHelpPopup
import com.btvplayer.tv.ui.components.SportsDayPickerPopup
import com.btvplayer.tv.ui.components.VoiceListeningOverlay
import com.btvplayer.tv.ui.components.VoiceSearchHint
import com.btvplayer.tv.ui.components.WeatherPopup
import com.btvplayer.tv.ui.components.rememberVoiceSearchLauncher
import com.btvplayer.tv.ui.components.FloatingGlassNavBar
import com.btvplayer.tv.ui.components.MainTab
import com.btvplayer.tv.ui.i18n.stringsFor
import com.btvplayer.tv.ui.i18n.matchLeagueName
import com.btvplayer.tv.ui.screens.HomeScreen
import com.btvplayer.tv.ui.screens.LiveTvScreen
import com.btvplayer.tv.ui.screens.PlaylistSetupScreen
import com.btvplayer.tv.ui.screens.RadioScreen
import com.btvplayer.tv.ui.screens.SettingsScreen
import com.btvplayer.tv.ui.screens.SportsScreen
import com.btvplayer.tv.ui.screens.VideoPlayerScreen
import com.btvplayer.tv.ui.screens.VodScreen
import com.btvplayer.tv.ui.screens.YouTubePlayerScreen
import com.btvplayer.tv.ui.screens.YouTubeScreen
import com.btvplayer.tv.youtube.YouTubeClient
import com.btvplayer.tv.ui.theme.BTvTheme
import com.btvplayer.tv.ui.theme.ThemeState
import com.btvplayer.tv.util.BootStartHelper
import com.btvplayer.tv.ui.theme.LiquidGlassBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    // Remote keys on TV boxes can be consumed before they reach Compose, so the fullscreen player
    // gets first refusal here, at the Activity, which is where the key truly lands.
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN) {
            val handled = FullscreenKeyRouter.handler?.invoke(event.keyCode) ?: false
            if (handled) return true
        }
        return super.dispatchKeyEvent(event)
    }

    // His box needed three presses to install an update: the first press only opens the "install
    // unknown apps" screen and the old code stopped there. The file is kept in UpdateRepository so
    // coming back from that screen finishes the install instead of asking him to press again.
    override fun onResume() {
        super.onResume()
        val apk = com.btvplayer.tv.data.UpdateRepository.pendingInstallApk ?: return
        val canInstall = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()
        if (!canInstall) return
        com.btvplayer.tv.data.UpdateRepository.pendingInstallApk = null
        runCatching { com.btvplayer.tv.data.UpdateRepository(applicationContext).installUpdate(apk) }
    }

    // Picture-in-picture: leaving the app while a channel or film plays keeps it running in the
    // small system window instead of stopping it.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!com.btvplayer.tv.player.PipBridge.hasPlayback) return
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        val params = android.app.PictureInPictureParams.Builder()
            .setAspectRatio(android.util.Rational(16, 9))
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        com.btvplayer.tv.player.PipBridge.inPip.value = isInPictureInPictureMode
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Read the picked theme before the first frame so a restart opens in the right theme.
        ThemeState.current.value = LocalStore(this).loadTheme()

        setContent {
            BTvTheme(theme = ThemeState.current.value) {
                BTvAppRoot()
            }
        }
    }
}

@Composable
private fun BTvAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val store = remember { LocalStore(context) }
    val iptvRepo = remember { IptvRepository() }
    val radioRepo = remember { RadioRepository() }
    val sportsRepo = remember { SportsRepository() }
    val updateRepo = remember { UpdateRepository(context) }
    val playerManager = remember { TvPlayerManager(context) }
    val extrasRepo = remember { ExtrasRepository(context) }

    // Top bar extras: data / voice / weather
    var showDataPopup by remember { mutableStateOf(false) }
    var showWeatherPopup by remember { mutableStateOf(false) }
    var showVoiceHint by remember { mutableStateOf(false) }
    var showVoiceOverlay by remember { mutableStateOf(false) }
    // Automatic night mode: a warm dim layer between 8pm and 6am. The tick makes it switch over on
    // its own if the app stays open across the boundary.
    val inPip by com.btvplayer.tv.player.PipBridge.inPip.collectAsState()
    var nightTick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nightTick += 1
        }
    }
    var showBootHelp by remember { mutableStateOf(false) }
    var showSportsDayPicker by remember { mutableStateOf(false) }
    var dataUsage by remember { mutableStateOf(DataUsageInfo(0L, 0L, "")) }
    var speedResult by remember { mutableStateOf<SpeedTestResult?>(null) }
    var speedRunning by remember { mutableStateOf(false) }
    var weather by remember { mutableStateOf<WeatherInfo?>(null) }
    var prayers by remember { mutableStateOf<PrayerTimes?>(null) }
    var weatherLoading by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { playerManager.release() }
    }

    var settings by remember { mutableStateOf(store.loadSettings().copy(theme = store.loadTheme())) }
    var playlists by remember { mutableStateOf(store.loadPlaylists()) }
    var catalog by remember { mutableStateOf(CachedCatalog()) }
    LaunchedEffect(Unit) { val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { store.loadCatalog() }; if (loaded != null && catalog.liveChannels.isEmpty()) catalog = loaded }
    var favorites by remember { mutableStateOf(store.loadFavorites()) }
    var reminders by remember { mutableStateOf(store.loadReminders()) }
    var pickedMatches by remember { mutableStateOf(store.loadPickedMatches()) }
    var watchHistory by remember { mutableStateOf(store.loadWatchHistory()) }
    var customStations by remember { mutableStateOf(store.loadCustomStations()) }
    var directoryStations by remember { mutableStateOf(radioRepo.builtInEgyptianStations()) }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    // Set by the Favorites tile on Home so Live TV opens on the Favorites category.
    var liveCategoryRequest by remember { mutableStateOf<String?>(null) }
    var liveCategoryRequestId by remember { mutableStateOf(0) }
    // The YouTube section is its own full screen inside the app, opened from the home tile.
    var showYouTube by remember { mutableStateOf(false) }
    // The YouTube video currently open in the in-app player (null when none).
    var ytPlaying by remember { mutableStateOf<com.btvplayer.tv.youtube.YtVideo?>(null) }
    var showSetup by remember { mutableStateOf(false) }
    var syncingPlaylist by remember { mutableStateOf(false) }
    var setupError by remember { mutableStateOf<String?>(null) }

    // Video player state
    var playingItem by remember { mutableStateOf<MediaItem?>(null) }
    var playingQueue by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

    // Sports state
    var selectedLeague by remember { mutableStateOf(settings.preferredLeagues.firstOrNull() ?: LeagueKey.EGYPT) }
    var sportsDayOffset by remember { mutableIntStateOf(0) }
    var matches by remember { mutableStateOf<List<MatchItem>>(emptyList()) }
    var sportsLoading by remember { mutableStateOf(false) }
    val previousScores = remember { mutableMapOf<String, Pair<Int, Int>>() }
    val previousStatus = remember { mutableMapOf<String, MatchStatus>() }
    val previousMinute = remember { mutableMapOf<String, String>() }

    // Radio state
    val activeRadioUrl by playerManager.activeRadioUrl.collectAsState()
    val playerIsPlaying by playerManager.isPlaying.collectAsState()
    var sleepTimerMin by remember { mutableIntStateOf(0) }

    // OTA Update state
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf<Int?>(null) }
    // Restored from the cache: a trip to the system's install-permission screen can recreate the
    // activity, and the old code then forgot the file it had already downloaded.
    var downloadedApk by remember { mutableStateOf(updateRepo.cachedUpdateFile()) }
    var updateStatusMsg by remember { mutableStateOf<String?>(null) }

    // Dynamic Island global toast
    var activeAlert by remember { mutableStateOf<DynamicAlert?>(null) }

    // Cache size shown in Settings
    var cacheSizeBytes by remember { mutableStateOf(0L) }

    val strings = stringsFor(settings.language)
    val layoutDir = if (settings.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    LaunchedEffect(Unit) { dataUsage = extrasRepo.sampleDataUsage() }

    LaunchedEffect(settings.videoQuality) {
        playerManager.setQuality(settings.videoQuality.maxHeight, settings.videoQuality.maxBitrate)
    }

    LaunchedEffect(settings.theme) {
        ThemeState.current.value = settings.theme
    }

    LaunchedEffect(settings.bufferPreset) {
        playerManager.applyBufferPreset(settings.bufferPreset)
    }

    LaunchedEffect(currentTab) {
        if (currentTab == MainTab.SETTINGS) {
            cacheSizeBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                CacheManager.sizeBytes(context)
            }
        }
    }

    // Going fullscreen closes any open popup so nothing is left floating over the video.
    LaunchedEffect(playingItem) {
        if (playingItem != null) {
            showDataPopup = false
            showWeatherPopup = false
            showVoiceHint = false
            showBootHelp = false
            showSportsDayPicker = false
            showVoiceOverlay = false
        }
    }

    LaunchedEffect(showWeatherPopup, settings.weatherCityId) {
        if (showWeatherPopup) {
            weatherLoading = true
            weather = extrasRepo.fetchWeather(settings.weatherCityId).getOrNull()
            prayers = extrasRepo.fetchPrayerTimes(settings.weatherCityId).getOrNull()
            weatherLoading = false
        }
    }

    /** The spoken assistant: tab jumps, channel playback, resume and stop, then plain search. */
    fun runVoiceQuery(query: String) {
        val isArabic = settings.language == AppLanguage.AR
        fun say(title: String, subtitle: String) {
            AlertBus.emit(DynamicAlert(kind = AlertKind.INFO, title = title, subtitle = subtitle, badge = "🎙"))
        }
        fun findInCatalog(q: String): MediaItem? =
            catalog.liveChannels.firstOrNull { it.title.contains(q, ignoreCase = true) }
                ?: catalog.movies.firstOrNull { it.title.contains(q, ignoreCase = true) }
                ?: catalog.series.firstOrNull { it.title.contains(q, ignoreCase = true) }

        when (val command = VoiceCommandParser.parse(query)) {
            is VoiceCommand.OpenTab -> {
                currentTab = when (command.tab) {
                    "live" -> MainTab.LIVE
                    "movies" -> MainTab.MOVIES
                    "series" -> MainTab.SERIES
                    "sports" -> MainTab.SPORTS
                    "radio" -> MainTab.RADIO
                    "settings" -> MainTab.SETTINGS
                    else -> MainTab.HOME
                }
            }
            is VoiceCommand.PlayChannel -> {
                val hit = findInCatalog(command.query)
                if (hit != null) {
                    playingQueue = emptyList()
                    if (hit.type == MediaType.LIVE) currentTab = MainTab.LIVE
                    playingItem = hit
                } else {
                    say(if (isArabic) "مفيش قناة بالاسم ده" else "No channel with that name", command.query)
                }
            }
            VoiceCommand.Resume -> {
                val last = watchHistory.firstOrNull()
                if (last == null) {
                    say(if (isArabic) "لسه مفيش حاجة اتفرجت عليها" else "Nothing watched yet", "")
                } else {
                    playingQueue = emptyList()
                    playingItem = MediaItem(
                        id = last.itemId,
                        title = last.title,
                        category = "",
                        streamUrl = last.streamUrl,
                        logoUrl = last.logoUrl,
                        type = last.type
                    )
                }
            }
            VoiceCommand.Stop -> {
                playingItem = null
                playerManager.player.pause()
            }
            is VoiceCommand.Search -> {
                val hit = findInCatalog(command.query)
                if (hit != null) {
                    playingQueue = emptyList()
                    if (hit.type == MediaType.LIVE) currentTab = MainTab.LIVE
                    playingItem = hit
                } else {
                    say(if (isArabic) "مفيش نتايج" else "No results", command.query)
                }
            }
            VoiceCommand.Unknown -> say(if (isArabic) "مفهمتش" else "Did not catch that", query)
        }
    }

    // Only used when the box has no speech service of its own.
    val startVoiceSearch = rememberVoiceSearchLauncher(settings.language) { query -> runVoiceQuery(query) }

    playerManager.autoReconnect = settings.autoReconnectEnabled

    val activePlaylist = remember(playlists, settings.activePlaylistId) {
        playlists.firstOrNull { it.id == settings.activePlaylistId } ?: playlists.firstOrNull()
    }

    val allStations = remember(directoryStations, customStations) {
        customStations + directoryStations
    }

    // If the saved catalog is missing (for example after an old cache wipe) and a subscription is
    // still configured, quietly fetch the list again instead of showing an empty app.
    LaunchedEffect(activePlaylist?.id, catalog.liveChannels.size) {
        val cfg = activePlaylist ?: return@LaunchedEffect
        if (catalog.liveChannels.isEmpty() && catalog.movies.isEmpty() && catalog.series.isEmpty()) {
            iptvRepo.syncPlaylist(cfg).onSuccess { synced ->
                if (synced.liveChannels.isNotEmpty() || synced.movies.isNotEmpty() || synced.series.isNotEmpty()) {
                    catalog = synced
                    store.saveCatalog(synced)
                }
            }
        }
    }

    // Listen for global Dynamic Island alerts
    LaunchedEffect(Unit) {
        AlertBus.alerts.collect { alert ->
            activeAlert = alert
            // The island is our own drawing, so its sound has to come from us; a goal or reminder
            // is heard even while a channel is playing on the media stream.
            if (settings.reminderSoundEnabled &&
                (alert.kind == AlertKind.REMINDER || alert.kind == AlertKind.GOAL)
            ) {
                AlertSound.play(context)
            }
            delay(4_500L)
            if (activeAlert?.id == alert.id) {
                activeAlert = null
            }
        }
    }

    // Sleep timer countdown for Radio
    LaunchedEffect(sleepTimerMin) {
        if (sleepTimerMin > 0) {
            delay(sleepTimerMin * 60_000L)
            playerManager.stop()
            sleepTimerMin = 0
            AlertBus.emit(
                DynamicAlert(
                    kind = AlertKind.INFO,
                    title = if (settings.language == AppLanguage.AR) "تم إيقاف الراديو" else "Radio Stopped",
                    subtitle = if (settings.language == AppLanguage.AR) "انتهى مؤقت النوم" else "Sleep timer finished",
                    badge = "ZZZ"
                )
            )
        }
    }

    // Load matches helper + live goal detection!
    suspend fun refreshSports(league: LeagueKey, notifyGoals: Boolean) {
        sportsLoading = true
        val fetched = sportsRepo.fetchMatches(settings, league, sportsDayOffset)

        // Match events: kick-off, goal, penalty shootout and full time. Each one is gated by its
        // own setting, and only the polling pass (notifyGoals) raises them so a screen refresh
        // never fires a notification.
        if (notifyGoals) {
            val isArabic = settings.language == AppLanguage.AR
            fetched.forEach { m ->
                val wasStatus = previousStatus[m.id]
                val wasMinute = previousMinute[m.id]
                val h = m.homeScore
                val a = m.awayScore
                val scoreLine = if (h != null && a != null) "$h - $a" else ""

                if (wasStatus == MatchStatus.UPCOMING && m.status == MatchStatus.LIVE && settings.notifyKickoff) {
                    SportsNotifier.post(
                        context,
                        "${m.id}_ko",
                        if (isArabic) "بدأت المباراة" else "Kick-off",
                        "${m.homeTeam} × ${m.awayTeam}",
                        "LIVE",
                        AlertKind.REMINDER,
                        settings.reminderSoundEnabled
                    )
                }

                if (m.status == MatchStatus.LIVE && m.minuteLabel == "PEN" && wasMinute != "PEN" && settings.notifyPenalty) {
                    SportsNotifier.post(
                        context,
                        "${m.id}_pen",
                        if (isArabic) "ركلات ترجيح" else "Penalty shootout",
                        "${m.homeTeam} $scoreLine ${m.awayTeam}",
                        "PEN",
                        AlertKind.GOAL,
                        settings.reminderSoundEnabled
                    )
                }

                if (wasStatus == MatchStatus.LIVE && m.status == MatchStatus.FINISHED && settings.notifyFullTime) {
                    SportsNotifier.post(
                        context,
                        "${m.id}_ft",
                        if (isArabic) "انتهت المباراة" else "Full time",
                        "${m.homeTeam} $scoreLine ${m.awayTeam}",
                        "FT",
                        AlertKind.REMINDER,
                        settings.reminderSoundEnabled
                    )
                }

                previousStatus[m.id] = m.status
                previousMinute[m.id] = m.minuteLabel
            }
        }
        if (notifyGoals && settings.goalPopupEnabled) {
            fetched.forEach { m ->
                val h = m.homeScore
                val a = m.awayScore
                if (m.status == MatchStatus.LIVE && h != null && a != null) {
                    val prev = previousScores[m.id]
                    if (prev != null && (prev.first != h || prev.second != a) && settings.notifyGoal) {
                        AlertBus.emit(
                            DynamicAlert(
                                kind = AlertKind.GOAL,
                                title = if (settings.language == AppLanguage.AR) {
                                    "جووول! ${m.homeTeam} $h - $a ${m.awayTeam}"
                                } else {
                                    "GOAL! ${m.homeTeam} $h - $a ${m.awayTeam}"
                                },
                                subtitle = "${strings.matchLeagueName(m)} • ${m.minuteLabel}",
                                badge = strings.liveBadge
                            )
                        )
                    }
                    previousScores[m.id] = h to a
                }
            }
        } else {
            fetched.forEach { m ->
                if (m.homeScore != null && m.awayScore != null) {
                    previousScores[m.id] = m.homeScore to m.awayScore
                }
            }
        }
        matches = fetched
        // Keep the home ticker fresh: a pick that plays today takes its live score, a pick from
        // another day keeps what it was stored with.
        val byId = fetched.associateBy { it.id }
        if (pickedMatches.any { byId.containsKey(it.id) }) {
            pickedMatches = pickedMatches.map { pick ->
                val live = byId[pick.id] ?: return@map pick
                pick.copy(
                    homeScore = live.homeScore,
                    awayScore = live.awayScore,
                    status = live.status,
                    minuteLabel = live.minuteLabel,
                    displayTime = live.displayTime,
                    homeBadge = pick.homeBadge.ifBlank { live.homeBadge },
                    awayBadge = pick.awayBadge.ifBlank { live.awayBadge }
                )
            }
            store.savePickedMatches(pickedMatches)
        }
        sportsLoading = false
    }

    LaunchedEffect(selectedLeague, currentTab, settings.preferredLeagues, sportsDayOffset) {
        if (currentTab == MainTab.SPORTS) {
            refreshSports(selectedLeague, notifyGoals = false)
        } else if (currentTab == MainTab.HOME) {
            delay(3_000L)
            val homeLeagues = settings.preferredLeagues
            val homeLeague = if (homeLeagues.size > 1) LeagueKey.ALL else (homeLeagues.firstOrNull() ?: selectedLeague)
            refreshSports(homeLeague, notifyGoals = false)
        }
    }

    // Periodic live score polling every 60 seconds when reminders exist or matches are live
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            if (sportsDayOffset == 0 && (matches.any { it.status == MatchStatus.LIVE } || reminders.isNotEmpty())) {
                refreshSports(selectedLeague, notifyGoals = true)
            }
        }
    }

    // Optional auto-check for online OTA updates on launch
    LaunchedEffect(Unit) {
        delay(4_000L)
        if (settings.autoCheckUpdates) {
            updateRepo.checkForUpdate(settings.updateManifestUrl).onSuccess { found ->
                if (found != null) {
                    updateInfo = found
                    AlertBus.emit(
                        DynamicAlert(
                            kind = AlertKind.UPDATE,
                            title = "${strings.updateAvailable}: ${found.versionName}",
                            subtitle = if (settings.language == AppLanguage.AR) "افتح الإعدادات للتحديث" else "Open Settings to update",
                            badge = "OTA"
                        )
                    )
                }
            }
        }
    }

    fun persistSettings(updated: AppSettings) {
        settings = updated
        store.saveSettings(updated)
        if (updated.theme != ThemeState.current.value) {
            ThemeState.current.value = updated.theme
        }
        store.saveTheme(updated.theme)
    }

    fun handleConnectPlaylist(config: PlaylistConfig) {
        scope.launch {
            syncingPlaylist = true
            setupError = null
            iptvRepo.syncPlaylist(config)
                .onSuccess { synced ->
                    val updatedConfig = config.copy(lastSyncedMs = System.currentTimeMillis())
                    val newList = (playlists.filterNot { it.id == config.id } + updatedConfig)
                    playlists = newList
                    store.savePlaylists(newList)
                    catalog = synced
                    store.saveCatalog(synced)
                    persistSettings(settings.copy(activePlaylistId = updatedConfig.id))
                    showSetup = false
                    currentTab = MainTab.HOME
                    AlertBus.emit(
                        DynamicAlert(
                            kind = AlertKind.INFO,
                            title = updatedConfig.name,
                            subtitle = "${strings.channelsCount(synced.liveChannels.size)} • ${strings.moviesCount(synced.movies.size)}",
                            badge = "OK"
                        )
                    )
                }
                .onFailure { err ->
                    setupError = err.message ?: "Connection failed"
                }
            syncingPlaylist = false
        }
    }

    fun loadDemo() {
        val demo = PlaylistConfig(id = "demo_playlist", name = "Demo Preview", type = PlaylistType.DEMO)
        handleConnectPlaylist(demo)
    }

    BackHandler(
        enabled = playingItem == null && !showSetup && currentTab != MainTab.HOME &&
            !showYouTube && ytPlaying == null
    ) { currentTab = MainTab.HOME }
    LaunchedEffect(playingItem) {
        com.btvplayer.tv.player.PipBridge.hasPlayback = playingItem != null
    }
    val habitBand = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) / 6
    val habitOrder = remember(habitBand, nightTick, watchHistory) {
        store.loadWatchHabits()
            .filterKeys { it.startsWith("$habitBand|") }
            .entries
            .sortedByDescending { it.value }
            .map { it.key.substringAfter('|') }
    }
    val nightHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val nightActive = settings.autoNightMode && nightTick >= 0 && (nightHour >= 20 || nightHour < 6)

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        LiquidGlassBackdrop {
            val activeVideo = playingItem
            if (activeVideo != null) {
                val resumePos = watchHistory.firstOrNull { it.itemId == activeVideo.id }?.positionMs ?: 0L
                VideoPlayerScreen(
                    strings = strings,
                    playerManager = playerManager,
                    item = activeVideo,
                    channelQueue = playingQueue,
                    isFavorite = favorites.contains(activeVideo.id),
                    resumeMs = resumePos,
                    onToggleFavorite = { id ->
                        favorites = if (favorites.contains(id)) favorites - id else favorites + id
                        store.saveFavorites(favorites)
                    },
                    onSwitchChannel = { ch -> playingItem = ch },
                    onSaveProgress = { it, pos, dur ->
                        val entry = WatchProgress(
                            itemId = it.id,
                            title = it.title,
                            streamUrl = it.streamUrl,
                            logoUrl = it.logoUrl,
                            type = it.type,
                            positionMs = pos,
                            durationMs = dur,
                            updatedAtMs = System.currentTimeMillis()
                        )
                        store.recordWatch(it.id, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) / 6)
                        val updated = listOf(entry) + watchHistory.filterNot { h -> h.itemId == it.id }
                        watchHistory = updated.take(30)
                        store.saveWatchHistory(watchHistory)
                    },
                    onBack = {
                        playerManager.stop()
                        val wasLive = playingItem?.type == MediaType.LIVE
                        playingItem = null
                        if (wasLive) currentTab = MainTab.LIVE
                    }
                )
            } else if (showSetup) {
                PlaylistSetupScreen(
                    strings = strings,
                    syncing = syncingPlaylist,
                    errorText = setupError,
                    onConnect = ::handleConnectPlaylist,
                    onLoadDemo = ::loadDemo,
                    onClose = { showSetup = false }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    FloatingGlassNavBar(
                        currentTab = currentTab,
                        language = settings.language,
                        strings = strings,
                        onSelectTab = { currentTab = it },
                        onOpenData = {
                            dataUsage = extrasRepo.sampleDataUsage()
                            showDataPopup = true
                        },
                        onOpenVoice = { showVoiceOverlay = true },
                        onOpenWeather = { showWeatherPopup = true }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                strings = strings,
                                hasPlaylist = activePlaylist != null,
                                catalog = catalog,
                                watchHistory = watchHistory,
                                liveMatches = matches,
                                onNavigate = { currentTab = it },
                                onOpenFavorites = {
                                    liveCategoryRequest = strings.favorites
                                    liveCategoryRequestId += 1
                                    currentTab = MainTab.LIVE
                                },
                                onOpenYouTube = { showYouTube = true },
                                onOpenSetup = { showSetup = true },
                                onLoadDemo = ::loadDemo,
                                onResumeItem = { hist ->
                                    playingQueue = emptyList()
                                    playingItem = MediaItem(
                                        id = hist.itemId,
                                        title = hist.title,
                                        category = "",
                                        streamUrl = hist.streamUrl,
                                        logoUrl = hist.logoUrl,
                                        type = hist.type
                                    )
                                },
                                pickedMatches = pickedMatches,
                                habitOrder = habitOrder,
                                favorites = favorites,
                                onPlayChannel = { channel ->
                                    playingQueue = emptyList()
                                    playingItem = channel
                                },
                                onPlayMovie = { movie ->
                                    playingQueue = emptyList()
                                    playingItem = movie
                                },
                                homeSectionOrder = settings.homeSectionOrder,
                                hiddenHomeSections = settings.hiddenHomeSections
                            )

                            MainTab.LIVE -> LiveTvScreen(
                                strings = strings,
                                channels = catalog.liveChannels,
                                allCategories = catalog.liveCategories,
                                playerManager = playerManager,
                                favorites = favorites,
                                initialCategory = liveCategoryRequest,
                                categoryRequestId = liveCategoryRequestId,
                                onToggleFavorite = { id ->
                                    favorites = if (favorites.contains(id)) favorites - id else favorites + id
                                    store.saveFavorites(favorites)
                                },
                                onPlayFullscreen = { ch, queue ->
                                    playingQueue = queue
                                    playingItem = ch
                                },
                                onOpenSetup = { showSetup = true }
                            )

                            MainTab.MOVIES -> VodScreen(
                                strings = strings,
                                items = catalog.movies,
                                isSeries = false,
                                favorites = favorites,
                                onToggleFavorite = { id ->
                                    favorites = if (favorites.contains(id)) favorites - id else favorites + id
                                    store.saveFavorites(favorites)
                                },
                                onPlayMovie = { movie ->
                                    playingQueue = emptyList()
                                    playingItem = movie
                                },
                                onLoadSeriesEpisodes = { emptyList() },
                                onPlayEpisode = { _, _, _ -> },
                                onOpenSetup = { showSetup = true }
                            )

                            MainTab.SERIES -> VodScreen(
                                strings = strings,
                                items = catalog.series,
                                isSeries = true,
                                favorites = favorites,
                                onToggleFavorite = { id ->
                                    favorites = if (favorites.contains(id)) favorites - id else favorites + id
                                    store.saveFavorites(favorites)
                                },
                                onPlayMovie = {},
                                onLoadSeriesEpisodes = { sId ->
                                    val cfg = activePlaylist ?: return@VodScreen emptyList()
                                    iptvRepo.fetchSeriesEpisodes(cfg, sId).getOrDefault(emptyList())
                                },
                                onPlayEpisode = { series, ep, episodeList ->
                                    // The whole season goes in the queue, so the player's next and
                                    // previous buttons walk the episodes instead of doing nothing.
                                    val eps = episodeList.map { item ->
                                        MediaItem(
                                            id = "ep_${item.id}",
                                            title = "${series.title} • S${item.season}E${item.episodeNum}",
                                            category = series.category,
                                            streamUrl = item.streamUrl,
                                            logoUrl = item.coverUrl.ifBlank { series.logoUrl },
                                            type = MediaType.EPISODE
                                        )
                                    }
                                    playingQueue = eps
                                    playingItem = eps.firstOrNull { it.id == "ep_${ep.id}" } ?: MediaItem(
                                        id = "ep_${ep.id}",
                                        title = "${series.title} • S${ep.season}E${ep.episodeNum}",
                                        category = series.category,
                                        streamUrl = ep.streamUrl,
                                        logoUrl = ep.coverUrl.ifBlank { series.logoUrl },
                                        type = MediaType.EPISODE
                                    )
                                },
                                onOpenSetup = { showSetup = true }
                            )

                            MainTab.SPORTS -> SportsScreen(
                                strings = strings,
                                selectedLeague = selectedLeague,
                                matches = matches,
                                reminders = reminders,
                                loading = sportsLoading,
                                dayOffset = sportsDayOffset,
                                onDayChange = { sportsDayOffset = it },
                                onOpenDayPicker = { showSportsDayPicker = true },
                                language = settings.language,
                                onSelectLeague = {
                                    selectedLeague = it
                                    persistSettings(settings.copy(preferredLeagues = listOf(it)))
                                },
                                onToggleReminder = { match ->
                                    val enabled = !reminders.contains(match.id)
                                    reminders = if (enabled) reminders + match.id else reminders - match.id
                                    store.saveReminders(reminders)
                                    pickedMatches = if (enabled) {
                                        (pickedMatches.filterNot { it.id == match.id } + PickedMatch(
                                            id = match.id,
                                            league = match.league,
                                            isCup = match.isCup,
                                            homeTeam = match.homeTeam,
                                            awayTeam = match.awayTeam,
                                            homeBadge = match.homeBadge,
                                            awayBadge = match.awayBadge,
                                            kickoffEpochMs = match.kickoffEpochMs,
                                            homeScore = match.homeScore,
                                            awayScore = match.awayScore,
                                            status = match.status,
                                            minuteLabel = match.minuteLabel,
                                            displayTime = match.displayTime
                                        )).sortedBy { it.kickoffEpochMs }
                                    } else {
                                        pickedMatches.filterNot { it.id == match.id }
                                    }
                                    store.savePickedMatches(pickedMatches)
                                    if (enabled) {
                                        ReminderScheduler.scheduleFiveMinutesBefore(context, match, settings.language)
                                        AlertBus.emit(
                                            DynamicAlert(
                                                kind = AlertKind.REMINDER,
                                                title = strings.reminderSetToast("${match.homeTeam} × ${match.awayTeam}"),
                                                subtitle = match.displayTime,
                                                badge = "-5m"
                                            )
                                        )
                                    } else {
                                        ReminderScheduler.cancel(context, match.id)
                                    }
                                },
                                onRefresh = { scope.launch { refreshSports(selectedLeague, notifyGoals = true) } },
                                onTestGoalAlert = {
                                    AlertBus.emit(
                                        DynamicAlert(
                                            kind = AlertKind.GOAL,
                                            title = if (settings.language == AppLanguage.AR) "جووول! الأهلي 2 - 1 الزمالك" else "GOAL! Al Ahly 2 - 1 Zamalek",
                                            subtitle = if (settings.language == AppLanguage.AR) "دقيقة 67' • الدوري المصري الممتاز" else "67' • Egyptian Premier League",
                                            badge = strings.liveBadge
                                        )
                                    )
                                }
                            )

                            MainTab.RADIO -> RadioScreen(
                                strings = strings,
                                language = settings.language,
                                stations = allStations,
                                activeUrl = activeRadioUrl,
                                isPlaying = playerIsPlaying,
                                sleepMinutes = sleepTimerMin,
                                onPlayStation = { st -> playerManager.playRadio(st.streamUrl) },
                                onTogglePlayPause = { playerManager.togglePlayPause() },
                                onCycleSleepTimer = {
                                    sleepTimerMin = when (sleepTimerMin) {
                                        0 -> 15
                                        15 -> 30
                                        30 -> 60
                                        else -> 0
                                    }
                                },
                                onRefreshDirectory = {
                                    scope.launch {
                                        radioRepo.fetchLiveEgyptianDirectory().onSuccess { list ->
                                            if (list.isNotEmpty()) directoryStations = list
                                        }
                                    }
                                },
                                onAddCustomStation = { name, url ->
                                    val st = RadioStation(
                                        id = "custom_${UUID.randomUUID()}",
                                        nameAr = name,
                                        nameEn = name,
                                        frequency = "Custom",
                                        streamUrl = url,
                                        isCustom = true
                                    )
                                    customStations = listOf(st) + customStations
                                    store.saveCustomStations(customStations)
                                },
                                onDeleteCustomStation = { id ->
                                    customStations = customStations.filterNot { it.id == id }
                                    store.saveCustomStations(customStations)
                                }
                            )

                            MainTab.SETTINGS -> SettingsScreen(
                                strings = strings,
                                settings = settings,
                                updateInfo = updateInfo,
                                updateChecking = updateChecking,
                                updateProgress = updateProgress,
                                updateReadyToInstall = downloadedApk != null,
                                updateStatusMsg = updateStatusMsg,
                                onUpdateSettings = ::persistSettings,
                                onCheckUpdates = {
                                    scope.launch {
                                        updateChecking = true
                                        updateStatusMsg = null
                                        updateRepo.checkForUpdate(settings.updateManifestUrl)
                                            .onSuccess { info ->
                                                updateInfo = info
                                                updateStatusMsg = if (info == null) strings.upToDate else strings.updateAvailable
                                            }
                                            .onFailure { updateStatusMsg = it.message }
                                        updateChecking = false
                                    }
                                },
                                onDownloadUpdate = {
                                    val url = updateInfo?.apkUrl ?: return@SettingsScreen
                                    scope.launch {
                                        updateProgress = 0
                                        // One retry: a dropped connection on a TV box should not mean
                                        // he has to start the whole thing again.
                                        var result = updateRepo.downloadApk(url, updateInfo?.sha256.orEmpty()) { pct -> updateProgress = pct }
                                        if (result.isFailure) {
                                            result = updateRepo.downloadApk(url, updateInfo?.sha256.orEmpty()) { pct -> updateProgress = pct }
                                        }
                                        result
                                            .onSuccess { file ->
                                                downloadedApk = file
                                                updateProgress = null
                                                updateStatusMsg = strings.installStarting
                                                // Straight into the system installer, no second press.
                                                val attempt = updateRepo.installUpdate(file)
                                                updateStatusMsg = when (attempt) {
                                                    com.btvplayer.tv.data.UpdateRepository.InstallAttempt.STARTED ->
                                                        strings.installStarting
                                                    com.btvplayer.tv.data.UpdateRepository.InstallAttempt.NEEDS_PERMISSION -> {
                                                        com.btvplayer.tv.data.UpdateRepository.pendingInstallApk = file
                                                        strings.installNeedsPermission
                                                    }
                                                    com.btvplayer.tv.data.UpdateRepository.InstallAttempt.NO_INSTALLER ->
                                                        strings.installNoInstaller
                                                    else -> strings.installNow
                                                }
                                            }
                                            .onFailure {
                                                updateProgress = null
                                                updateStatusMsg = it.message
                                            }
                                    }
                                },
                                onInstallUpdate = {
                                    val ready = downloadedApk ?: updateRepo.cachedUpdateFile()
                                    if (ready == null) {
                                        updateStatusMsg = if (settings.language == AppLanguage.AR) {
                                            "مفيش ملف تحديث جديد، نزّل التحديث تاني"
                                        } else {
                                            "There is no newer update file, download it again"
                                        }
                                        return@SettingsScreen
                                    }
                                    downloadedApk = ready
                                    updateStatusMsg = when (updateRepo.installUpdate(ready)) {
                                        com.btvplayer.tv.data.UpdateRepository.InstallAttempt.STARTED ->
                                            strings.installStarting
                                        com.btvplayer.tv.data.UpdateRepository.InstallAttempt.NEEDS_PERMISSION -> {
                                            com.btvplayer.tv.data.UpdateRepository.pendingInstallApk = ready
                                            strings.installNeedsPermission
                                        }
                                        com.btvplayer.tv.data.UpdateRepository.InstallAttempt.NO_INSTALLER ->
                                            strings.installNoInstaller
                                        com.btvplayer.tv.data.UpdateRepository.InstallAttempt.FILE_MISSING ->
                                            if (settings.language == AppLanguage.AR) {
                                                "الملف ناقص، نزّل التحديث تاني"
                                            } else {
                                                "The file is incomplete, download it again"
                                            }
                                    }
                                },
                                onOpenSetup = { showSetup = true },
                                onToggleLaunchOnBoot = {
                                    val next = !settings.launchOnBoot
                                    persistSettings(settings.copy(launchOnBoot = next))
                                    // Turning it on is only half the job on OEM builds: show what to allow
                                    // and offer the system screen where it is allowed.
                                    showBootHelp = next
                                },
                                cacheSizeBytes = cacheSizeBytes,
                                onClearCache = {
                                    // Only the app cache (images, temporary files). The subscription,
                                    // logins, favourites and settings are never touched here.
                                    val freed = CacheManager.clear(context)
                                    AlertBus.emit(
                                        DynamicAlert(
                                            kind = AlertKind.INFO,
                                            title = strings.cacheCleared,
                                            subtitle = CacheManager.formatBytes(freed),
                                            badge = "OK"
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // The YouTube section runs in its own window. That is what keeps the remote inside it:
            // the keys cannot reach the screen behind, focus starts on a real control in here, and
            // Back leaves one level (section -> home, player -> section) instead of closing the app.
            if (showYouTube && playingItem == null && ytPlaying == null) {
                Dialog(
                    onDismissRequest = { showYouTube = false },
                    properties = fullScreenDialog()
                ) {
                    FullScreenDialogWindow {
                    YouTubeScreen(
                        strings = strings,
                        onBack = { showYouTube = false },
                        onPlay = { video ->
                            // YouTube no longer hands out direct streams to third-party clients, so the
                            // video plays in the official embedded player inside our own screen.
                            ytPlaying = video
                            showYouTube = false
                        }
                    )
                    }
                }
            }

            // The player draws in the app's own window, not in a dialog: a dialog is a separate
            // surface and video in one came out as sound with no picture. The section stays in its
            // own window (that is what keeps the remote in), and the player consumes every direction
            // key itself, so focus still cannot walk out to the screen behind.
            ytPlaying?.let { video ->
                YouTubePlayerScreen(
                    video = video,
                    onBack = {
                        ytPlaying = null
                        showYouTube = true
                    }
                )
            }

            if (showDataPopup) {
                DataUsagePopup(
                    language = settings.language,
                    usage = dataUsage,
                    quality = settings.videoQuality,
                    dataSaver = settings.dataSaverEnabled,
                    speedResult = speedResult,
                    speedRunning = speedRunning,
                    onQualityChange = { q -> persistSettings(settings.copy(videoQuality = q)) },
                    onToggleDataSaver = { persistSettings(settings.copy(dataSaverEnabled = !settings.dataSaverEnabled)) },
                    onRunSpeedTest = {
                        if (!speedRunning) {
                            speedRunning = true
                            scope.launch {
                                speedResult = extrasRepo.runSpeedTest().getOrNull()
                                speedRunning = false
                                dataUsage = extrasRepo.sampleDataUsage()
                            }
                        }
                    },
                    onReset = {
                        extrasRepo.resetDataUsage()
                        dataUsage = extrasRepo.sampleDataUsage()
                    },
                    onClose = { showDataPopup = false }
                )
            }

            if (showWeatherPopup) {
                WeatherPopup(
                    language = settings.language,
                    city = extrasRepo.city(settings.weatherCityId),
                    cities = extrasRepo.cities,
                    weather = weather,
                    prayers = prayers,
                    loading = weatherLoading,
                    onCityChange = { id -> persistSettings(settings.copy(weatherCityId = id)) },
                    onRefresh = {
                        scope.launch {
                            weatherLoading = true
                            weather = extrasRepo.fetchWeather(settings.weatherCityId).getOrNull()
                            prayers = extrasRepo.fetchPrayerTimes(settings.weatherCityId).getOrNull()
                            weatherLoading = false
                        }
                    },
                    onClose = { showWeatherPopup = false }
                )
            }

            if (showVoiceOverlay) {
                VoiceListeningOverlay(
                    language = settings.language,
                    onResult = { query ->
                        showVoiceOverlay = false
                        runVoiceQuery(query)
                    },
                    onFallbackToSystem = {
                        showVoiceOverlay = false
                        showVoiceHint = true
                        startVoiceSearch()
                    },
                    onClose = { showVoiceOverlay = false }
                )
            }

            if (showVoiceHint) {
                VoiceSearchHint(language = settings.language, onClose = { showVoiceHint = false })
            }

            if (showSportsDayPicker) {
                SportsDayPickerPopup(
                    language = settings.language,
                    selectedOffset = sportsDayOffset,
                    onSelect = { sportsDayOffset = it },
                    onClose = { showSportsDayPicker = false }
                )
            }

            if (showBootHelp) {
                BootStartHelpPopup(
                    language = settings.language,
                    onOpenSettings = {
                        BootStartHelper.openAutostartSettings(context)
                        showBootHelp = false
                    },
                    onClose = { showBootHelp = false }
                )
            }

            // Automatic night mode: warm dim layer over the whole UI, under the alerts so a goal
            // popup stays crisp.
            if (nightActive && !inPip) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x16FF9F0A))
                )
            }

            // Global Dynamic Island Alert Overlay above EVERYTHING (including Fullscreen Video!)
            if (!inPip) {
                DynamicIslandOverlay(
                    alert = activeAlert,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }
}

/** A dialog that is a whole screen, not a card: no default width, no system insets carving it up. */
private fun fullScreenDialog() = DialogProperties(
    usePlatformDefaultWidth = false,
    decorFitsSystemWindows = false
)

/**
 * A dialog window is not hardware accelerated by default, and a WebView inside one then plays the
 * audio with no picture at all. Turning the flag on is what lets the embedded player draw frames.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun FullScreenDialogWindow(content: @Composable () -> Unit) {
    val view = LocalView.current
    SideEffect {
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
        }
    }
    content()
}
