package com.btvplayer.tv.ui.screens

import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
    val resizeModes = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to strings.aspectFit,
        AspectRatioFrameLayout.RESIZE_MODE_FILL to strings.aspectFill,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to strings.aspectZoom
    )

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(item.streamUrl) {
        playerManager.playVideo(item.streamUrl, startPositionMs = if (item.type == MediaType.LIVE) 0L else resumeMs)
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
                        if (!showOsd) showOsd = true else playerManager.togglePlayPause()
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
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = playerManager.player
                    useController = false
                    keepScreenOn = true
                    resizeMode = resizeModes[resizeModeIdx].first
                    // The player must never take focus or swallow D-pad keys: the screen around it
                    // owns the remote.
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                }
            },
            update = { view ->
                view.resizeMode = resizeModes[resizeModeIdx].first
            },
            modifier = Modifier.fillMaxSize()
        )

        if (showChannelList && item.type == MediaType.LIVE) {
            // Channel list inside fullscreen, so zapping never leaves the player.
            GlassSurface(
                shape = RoundedCornerShape(28.dp),
                strong = true,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp)
                    .width(360.dp)
                    .fillMaxHeight(0.82f)
                    .focusRequester(channelListFocus)
                    .focusable()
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
                        items(channelQueue, key = { it.id }) { channel ->
                            val isCurrent = channel.id == item.id
                            ChannelListRow(
                                label = if (channel.channelNumber > 0) "${channel.channelNumber}  ${channel.title}" else channel.title,
                                isCurrent = isCurrent,
                                onClick = {
                                    showChannelList = false
                                    if (!isCurrent) onSwitchChannel(channel)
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

        // Liquid Glass Floating OSD Overlay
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
                    .padding(28.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(label = strings.back, icon = Icons.Rounded.ArrowBack, onClick = onBack)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(item.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Text(item.category, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.size(1.dp))

                GlassSurface(shape = RoundedCornerShape(28.dp), strong = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.type == MediaType.LIVE && channelQueue.size > 1 && currentIdx >= 0) {
                            GlassPillButton(
                                label = "",
                                icon = Icons.Rounded.SkipPrevious,
                                onClick = { onSwitchChannel(channelQueue[(currentIdx - 1 + channelQueue.size) % channelQueue.size]) }
                            )
                        }
                        GlassPillButton(
                            label = if (isPlaying) strings.pause else strings.play,
                            primary = true,
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            onClick = { playerManager.togglePlayPause() }
                        )
                        if (item.type == MediaType.LIVE && channelQueue.size > 1 && currentIdx >= 0) {
                            GlassPillButton(
                                label = "",
                                icon = Icons.Rounded.SkipNext,
                                onClick = { onSwitchChannel(channelQueue[(currentIdx + 1) % channelQueue.size]) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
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
                    }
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
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val bg = if (focused) Color.White else Color(0xE6101A2B)
    val fg = if (focused) Color(0xFF0B1220) else Color.White
    Row(
        modifier = Modifier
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
