package com.btvplayer.tv.ui.screens

import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.btvplayer.tv.data.MediaItem
import com.btvplayer.tv.data.MediaType
import com.btvplayer.tv.player.FullscreenKeyRouter
import com.btvplayer.tv.player.Screenshot
import com.btvplayer.tv.player.TvPlayerManager
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    strings: AppStrings,
    playerManager: TvPlayerManager,
    item: MediaItem,
    channelQueue: List<MediaItem>,
    isFavorite: Boolean,
    resumeMs: Long,
    onToggleFavorite: (String) -> Unit,
    onSwitchChannel: (MediaItem) -> Unit,
    onSaveProgress: (MediaItem, Long, Long) -> Unit,
    onBack: () -> Unit
) {
    val isPlaying by playerManager.isPlaying.collectAsState()
    val isBuffering by playerManager.isBuffering.collectAsState()
    val streamError by playerManager.error.collectAsState()

    var showOsd by remember { mutableStateOf(true) }
    var lastBackMs by remember { mutableStateOf(0L) }
    var resizeModeIdx by remember { mutableIntStateOf(0) }
    // The banner shows the wall clock and, when the player knows it, the stream resolution.
    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
        while (true) {
            clockText = fmt.format(java.util.Date())
            delay(20_000L)
        }
    }
    var resolutionText by remember { mutableStateOf("") }
    // VOD progress: the real position and duration the player reports, never a guessed timeline.
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    LaunchedEffect(item.streamUrl, item.type) {
        if (item.type == MediaType.LIVE) {
            positionMs = 0L
            durationMs = 0L
        } else {
            while (true) {
                positionMs = runCatching { playerManager.player.currentPosition }.getOrDefault(0L)
                durationMs = runCatching { playerManager.player.duration }.getOrDefault(0L)
                delay(500L)
            }
        }
    }
    // Track lists for the options panel; empty when the stream offers no choice.
    var audioChoices by remember { mutableStateOf<List<TvPlayerManager.TrackChoice>>(emptyList()) }
    var textChoices by remember { mutableStateOf<List<TvPlayerManager.TrackChoice>>(emptyList()) }
    // Quality caps: only caps on what the stream carries, never a promised rendition.
    var qualityIdx by remember { mutableStateOf(0) }
    LaunchedEffect(item.streamUrl) {
        while (true) {
            val format = runCatching { playerManager.player.videoFormat }.getOrNull()
            if (format != null && format.width > 0) {
                val h = format.height
                val label = if (h >= 2000) "4K" else "${h}p"
                val fps = format.frameRate.takeIf { it > 0f }?.let { " · ${it.toInt()}fps" }.orEmpty()
                resolutionText = label + fps
            }
            delay(3_000L)
        }
    }
    val resizeModes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to strings.aspectFit,
        AspectRatioFrameLayout.RESIZE_MODE_FILL to strings.aspectFill,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to strings.aspectZoom
    )

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(item.streamUrl) {
        playerManager.playVideo(
            item.streamUrl,
            startPositionMs = if (item.type == MediaType.LIVE) 0L else resumeMs,
            live = item.type == MediaType.LIVE
        )
        showOsd = true
    }

    LaunchedEffect(showOsd, isPlaying) {
        if (showOsd && isPlaying) {
            delay(4_500L)
            showOsd = false
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    DisposableEffect(item.id) {
        onDispose {
            if (item.type != MediaType.LIVE) {
                val pos = playerManager.player.currentPosition
                val dur = playerManager.player.duration.coerceAtLeast(0L)
                if (pos > 3_000L) {
                    onSaveProgress(item, pos, dur)
                }
            }
        }
    }

    val currentIdx = channelQueue.indexOfFirst { it.id == item.id }
    // Channel list inside fullscreen: the left arrow opens it instead of dropping back to Live TV.
    var showChannelList by remember { mutableStateOf(false) }
    // Two-screen mode: a second, independent player so two channels run side by side.
    val appContext = androidx.compose.ui.platform.LocalContext.current
    val secondManager = remember { TvPlayerManager(appContext) }
    var dualChannel by remember { mutableStateOf<MediaItem?>(null) }
    var dualPicker by remember { mutableStateOf(false) }
    var dualFailed by remember { mutableStateOf(false) }
    var playerSurfaceView by remember { mutableStateOf<android.view.View?>(null) }
    var shotMessage by remember { mutableStateOf<String?>(null) }
    val dualError by secondManager.error.collectAsState()
    LaunchedEffect(dualError) { if (!dualError.isNullOrBlank()) dualFailed = true }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { secondManager.stop() }
            runCatching { secondManager.release() }
        }
    }
    // Holding OK opens the small options panel, as his reference banner says.
    var showOptions by remember { mutableStateOf(false) }
    LaunchedEffect(item.streamUrl, showOptions) {
        while (true) {
            if (showOptions) {
                audioChoices = runCatching { playerManager.trackChoices(false) }.getOrDefault(emptyList())
                textChoices = runCatching { playerManager.trackChoices(true) }.getOrDefault(emptyList())
            }
            delay(1_500L)
        }
    }
    val channelListFocus = remember { FocusRequester() }

    // The list has to own the D-pad while it is open, otherwise up/down would keep zapping the
    // channel behind it. Focus is requested on every open, after the list has been laid out.
    LaunchedEffect(showChannelList) {
        if (showChannelList) {
            delay(80)
            runCatching { channelListFocus.requestFocus() }
        } else {
            // Closing the list hands the remote back to the player, so zapping and Back work again.
            delay(40)
            runCatching { focusRequester.requestFocus() }
        }
    }

    // The Activity routes D-pad left here first, because on a TV box the key can be consumed by the
    // player surface or the window before Compose sees it.
    DisposableEffect(Unit) {
        FullscreenKeyRouter.handler = { keyCode ->
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT && item.type == MediaType.LIVE) {
                showChannelList = !showChannelList
                true
            } else {
                false
            }
        }
        onDispose { FullscreenKeyRouter.handler = null }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            // Preview phase: the PlayerView is an Android view that consumes D-pad keys itself,
            // so the handler has to see them before the surface does.
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                if (showChannelList) {
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DPAD_LEFT -> {
                            showChannelList = false
                            return@onPreviewKeyEvent true
                        }
                        // Up, down, centre and enter stay with the focused list so he can move and
                        // pick a channel without leaving the player.
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> return@onPreviewKeyEvent false
                        else -> Unit
                    }
                }
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (event.nativeKeyEvent.repeatCount >= 2) {
                            // Held down: the options panel, not a pause.
                            showOptions = !showOptions
                            showOsd = true
                        } else if (!showOsd) {
                            showOsd = true
                        } else {
                            playerManager.togglePlayPause()
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                        if (item.type == MediaType.LIVE && channelQueue.size > 1 && currentIdx >= 0) {
                            onSwitchChannel(channelQueue[(currentIdx + 1) % channelQueue.size])
                        }
                        showOsd = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        if (item.type == MediaType.LIVE && channelQueue.size > 1 && currentIdx >= 0) {
                            onSwitchChannel(channelQueue[(currentIdx - 1 + channelQueue.size) % channelQueue.size])
                        }
                        showOsd = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (item.type == MediaType.LIVE) {
                            // Same toggle as the Activity router. Whichever of the two sees the key
                            // first opens the list, and the other one never runs for that press.
                            showChannelList = !showChannelList
                        } else {
                            playerManager.player.seekTo((playerManager.player.currentPosition - 15_000L).coerceAtLeast(0L))
                            showOsd = true
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (showChannelList) {
                            showChannelList = false
                        } else if (showOptions) {
                            showOptions = false
                        } else if (!showOsd) {
                            showOsd = true
                            showOptions = true
                        } else if (item.type != MediaType.LIVE) {
                            playerManager.player.seekTo(playerManager.player.currentPosition + 15_000L)
                        }
                        showOsd = true
                        true
                    }
                    KeyEvent.KEYCODE_BACK -> {
                        if (showChannelList) {
                            showChannelList = false
                        } else {
                            val now = System.currentTimeMillis()
                            if (now - lastBackMs < 900L) onBack() else { lastBackMs = now; showOsd = true }
                        }
                        true
                    }
                    else -> {
                        showOsd = true
                        false
                    }
                }
            }
    ) {
        if (dualChannel != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PlayerSurface(playerManager.player, resizeModes[resizeModeIdx].first) {
                        playerSurfaceView = it
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PlayerSurface(secondManager.player, resizeModes[resizeModeIdx].first) { }
                    if (dualFailed) {
                        // The second stream can be refused by the subscription's connection limit
                        // or by the box's decoder; say so plainly and let him pick another.
                        GlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            strong = true,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.twoScreensFailed,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassPillButton(
                                        label = strings.twoScreensPick,
                                        onClick = { dualFailed = false; dualPicker = true; showChannelList = true; showOptions = false }
                                    )
                                    GlassPillButton(
                                        label = strings.turnOff,
                                        onClick = { dualChannel = null; dualFailed = false; runCatching { secondManager.stop() } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            PlayerSurface(playerManager.player, resizeModes[resizeModeIdx].first) {
                playerSurfaceView = it
            }
        }

        if (showChannelList && item.type == MediaType.LIVE) {
            // Channel list inside fullscreen, so zapping never leaves the player.
            GlassSurface(
                shape = RoundedCornerShape(28.dp),
                strong = false,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp)
                    .width(360.dp)
                    .fillMaxHeight(0.82f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = strings.tabLive,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(channelQueue, key = { _, ch -> ch.id }) { index, channel ->
                            val isCurrent = channel.id == item.id
                            ChannelListRow(
                                modifier = if (index == 0) Modifier.focusRequester(channelListFocus) else Modifier,
                                label = if (channel.channelNumber > 0) "${channel.channelNumber}  ${channel.title}" else channel.title,
                                isCurrent = isCurrent,
                                onClick = {
                                    if (dualPicker) {
                                        dualPicker = false
                                        showChannelList = false
                                        dualFailed = false
                                        dualChannel = channel
                                        runCatching { secondManager.playVideo(channel.streamUrl, live = true) }
                                    } else {
                                        showChannelList = false
                                        if (!isCurrent) onSwitchChannel(channel)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }


        if (isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            )
        }

        if (!streamError.isNullOrBlank()) {
            GlassSurface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "${strings.reconnecting}\n$streamError",
                    color = LiquidPalette.GoldAccent,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(18.dp)
                )
            }
        }

        // Liquid Glass Floating OSD: the live banner he asked for, in our own glass style.
        AnimatedVisibility(
            visible = showOsd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x99000000), Color.Transparent, Color.Transparent, Color(0xCC000000))
                        )
                    )
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(label = strings.back, icon = Icons.Rounded.ArrowBack, onClick = onBack)
                    Text(item.category, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                }

                if (showOptions) {
                    GlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        strong = true,
                        modifier = Modifier.width(340.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.optionsTitle,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (resolutionText.isNotBlank()) {
                                Text(resolutionText, color = LiquidPalette.TextSecondary, fontSize = 11.sp)
                            }
                            GlassPillButton(
                                label = resizeModes[resizeModeIdx].second,
                                icon = Icons.Rounded.AspectRatio,
                                onClick = { resizeModeIdx = (resizeModeIdx + 1) % resizeModes.size }
                            )
                            GlassPillButton(
                                label = strings.favorites,
                                icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                onClick = { onToggleFavorite(item.id) }
                            )

                            if (item.type == MediaType.LIVE) {
                                GlassPillButton(
                                    label = if (dualChannel == null) strings.twoScreens else strings.turnOff,
                                    onClick = {
                                        if (dualChannel == null) {
                                            dualPicker = true
                                            dualFailed = false
                                            showChannelList = true
                                            showOptions = false
                                        } else {
                                            dualChannel = null
                                            dualFailed = false
                                            runCatching { secondManager.stop() }
                                        }
                                    }
                                )
                            }
                            GlassPillButton(
                                label = strings.screenshot,
                                onClick = {
                                    val act = appContext as? android.app.Activity
                                    val anchorView = playerSurfaceView
                                    if (act != null && anchorView != null) {
                                        Screenshot.capture(act.window, anchorView) { path ->
                                            shotMessage = if (path != null) "${strings.shotSaved}: $path" else strings.shotFailed
                                        }
                                    } else {
                                        shotMessage = strings.shotFailed
                                    }
                                }
                            )

                            Text(strings.quality, color = LiquidPalette.TextSecondary, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                qualityCaps.forEachIndexed { index, cap ->
                                    GlassPillButton(
                                        label = if (cap == 0) strings.qualityAuto else "${cap}p",
                                        icon = if (qualityIdx == index) Icons.Rounded.Check else null,
                                        onClick = {
                                            qualityIdx = index
                                            runCatching { playerManager.setMaxVideoHeight(cap) }
                                        }
                                    )
                                }
                            }

                            // Only shown when the stream really carries more than one option.
                            if (audioChoices.size > 1) {
                                Text(strings.audioTrack, color = LiquidPalette.TextSecondary, fontSize = 11.sp)
                                audioChoices.forEach { choice ->
                                    GlassPillButton(
                                        label = choice.label,
                                        onClick = { runCatching { playerManager.selectTrack(choice) } }
                                    )
                                }
                            }
                            if (textChoices.isNotEmpty()) {
                                Text(strings.subtitleTrack, color = LiquidPalette.TextSecondary, fontSize = 11.sp)
                                textChoices.forEach { choice ->
                                    GlassPillButton(
                                        label = choice.label,
                                        onClick = { runCatching { playerManager.selectTrack(choice) } }
                                    )
                                }
                                GlassPillButton(
                                    label = strings.subtitlesOff,
                                    onClick = { runCatching { playerManager.disableSubtitles() } }
                                )
                            }
                        }
                    }
                }

                PlayerInfoBanner(
                    strings = strings,
                    item = item,
                    isLive = item.type == MediaType.LIVE,
                    isPlaying = isPlaying,
                    isFavorite = isFavorite,
                    aspectLabel = resizeModes[resizeModeIdx].second,
                    hasNeighbours = item.type == MediaType.LIVE && channelQueue.size > 1 && currentIdx >= 0,
                    clockText = clockText,
                    resolutionText = resolutionText,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onBack = onBack,
                    onPrev = {
                        if (currentIdx >= 0 && channelQueue.isNotEmpty()) {
                            onSwitchChannel(channelQueue[(currentIdx - 1 + channelQueue.size) % channelQueue.size])
                        }
                    },
                    onNext = {
                        if (currentIdx >= 0 && channelQueue.isNotEmpty()) {
                            onSwitchChannel(channelQueue[(currentIdx + 1) % channelQueue.size])
                        }
                    },
                    onTogglePlay = { playerManager.togglePlayPause() },
                    onCycleAspect = { resizeModeIdx = (resizeModeIdx + 1) % resizeModes.size },
                    onToggleFavorite = { onToggleFavorite(item.id) },
                    onRestart = {
                        if (item.type == MediaType.LIVE) {
                            playerManager.playVideo(item.streamUrl, startPositionMs = 0L)
                        } else {
                            playerManager.player.seekTo(0L)
                        }
                        showOsd = true
                    }
                )
                shotMessage?.let { msg ->
                    Text(
                        text = msg,
                        color = LiquidPalette.EmeraldLive,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

/**
 * The player info banner: channel badge and number, the current programme with what comes next,
 * the quick actions on the right, the wall clock and the stream resolution when the player knows it.
 */
@Composable
private fun PlayerInfoBanner(
    strings: AppStrings,
    item: MediaItem,
    isLive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    aspectLabel: String,
    hasNeighbours: Boolean,
    clockText: String,
    resolutionText: String,
    positionMs: Long,
    durationMs: Long,
    onBack: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTogglePlay: () -> Unit,
    onCycleAspect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRestart: () -> Unit
) {
    // A bit smaller than full width and genuinely see-through: a dark tint keeps white text
    // readable over bright video without the solid glass fill covering the picture.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 34.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0x33000000))
                .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(20.dp))
        ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(40.dp)
                        )
                    } else {
                        Text(
                            text = item.title.take(2).uppercase(),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (item.channelNumber > 0) "${item.channelNumber}  ${item.title}" else item.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLive) {
                            Text(
                                text = strings.liveBadge,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(LiquidPalette.EmeraldLive)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = item.nowPlaying.ifBlank { item.category },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.nextPlaying.isNotBlank()) {
                        Text(
                            text = "${strings.nextProgramme} · ${item.nextPlaying}",
                            color = LiquidPalette.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(clockText, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    if (resolutionText.isNotBlank()) {
                        Text(resolutionText, color = LiquidPalette.TextSecondary, fontSize = 11.sp)
                    }
                }
            }

            // VOD progress: real position and duration from the player, with the percentage.
            if (durationMs > 0L) {
                Spacer(Modifier.height(8.dp))
                val ratio = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatClock(positionMs),
                        color = LiquidPalette.TextSecondary,
                        fontSize = 10.sp
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(LiquidPalette.EmeraldLive)
                        )
                    }
                    Text(
                        text = "${formatClock(durationMs)}  ·  ${(ratio * 100).toInt()}%",
                        color = LiquidPalette.TextSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasNeighbours) {
                    GlassPillButton(label = "", icon = Icons.Rounded.SkipPrevious, onClick = onPrev)
                }
                GlassPillButton(
                    label = if (isPlaying) strings.pause else strings.play,
                    primary = true,
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    onClick = onTogglePlay
                )
                if (hasNeighbours) {
                    GlassPillButton(label = "", icon = Icons.Rounded.SkipNext, onClick = onNext)
                }
                GlassPillButton(label = "", icon = Icons.Rounded.Refresh, onClick = onRestart)
                Spacer(Modifier.weight(1f))
                GlassPillButton(
                    label = aspectLabel,
                    icon = Icons.Rounded.AspectRatio,
                    onClick = onCycleAspect
                )
                GlassPillButton(
                    label = "",
                    icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    onClick = onToggleFavorite
                )
            }
        }
        }
    }
}

/**
 * A channel row in the fullscreen list. It is drawn over live video, so the colours cannot be
 * translucent: a light pill over a bright frame left the name unreadable. Focused is a solid white
 * pill with dark text, everything else is near-solid dark with white text.
 */
@Composable
private fun ChannelListRow(
    label: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val bg = if (focused) Color.White else Color(0xE6101A2B)
    val fg = if (focused) Color(0xFF0B1220) else Color.White
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(
                width = if (isCurrent) 2.dp else 1.dp,
                color = if (isCurrent) LiquidPalette.EmeraldLive else Color(0x33FFFFFF),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (focused) Color(0xFF0B1220) else LiquidPalette.EmeraldLive)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** mm:ss (or h:mm:ss for long films) for the progress row. */
private fun formatClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val sec = total % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Video height caps for the options menu; 0 is Auto (no cap). */
private val qualityCaps = listOf(0, 1080, 720, 480)

/** One player surface. Used once normally, twice in two-screen mode. */
@Composable
private fun PlayerSurface(
    player: androidx.media3.exoplayer.ExoPlayer,
    resizeMode: Int,
    onView: (android.view.View) -> Unit
) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = false
                keepScreenOn = true
                this.resizeMode = resizeMode
                // The player must never take focus or swallow D-pad keys: the screen around it
                // owns the remote.
                isFocusable = false
                isFocusableInTouchMode = false
                descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }.also(onView)
        },
        update = { view ->
            view.player = player
            view.resizeMode = resizeMode
        },
        modifier = Modifier.fillMaxSize()
    )
}
