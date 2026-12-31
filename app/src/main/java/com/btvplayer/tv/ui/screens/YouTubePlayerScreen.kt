package com.btvplayer.tv.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette
import com.btvplayer.tv.youtube.YtVideo
import kotlinx.coroutines.delay

/**
 * YouTube playback, through YouTube's own official embedded player and nothing else.
 *
 * The page is YouTube's embed page, opened as the page itself rather than inside a wrapper document
 * we write: YouTube then lays out and sizes its own player, so there is no sizing race for us to
 * lose. We send our app id as the referer, which is what the embed requires of an app client, and
 * we drive the player element the page itself exposes.
 *
 * YouTube's own chrome is hidden and replaced by a bar of ours, so the title and the progress are
 * shown once rather than twice.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayerScreen(
    video: YtVideo,
    onBack: () -> Unit
) {
    var errorText by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    var started by remember { mutableStateOf(false) }

    // Controls (progress bar + settings button) show on any key press and at the start.
    // DOWN or MENU opens the player-settings panel and pins everything until it is closed.
    var settingsOpen by remember { mutableStateOf(false) }
    var shownAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val controlsVisible = settingsOpen || now - shownAt < 5_000
    var speed by remember { mutableStateOf(1f) }
    var muted by remember { mutableStateOf(false) }
    var captionsOn by remember { mutableStateOf(false) }
    var qualities by remember { mutableStateOf<List<String>>(emptyList()) }
    var qualityLabel by remember { mutableStateOf("auto") }
    val settingsFocus = remember { FocusRequester() }
    LaunchedEffect(settingsOpen) {
        if (settingsOpen) {
            repeat(20) {
                if (runCatching { settingsFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                delay(30)
            }
        }
    }

    val anchor = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { anchor.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(30)
        }
    }
    BackHandler(enabled = true) {
        if (settingsOpen) {
            settingsOpen = false
            shownAt = System.currentTimeMillis()
        } else onBack()
    }

    fun js(code: String) {
        runCatching { webView?.evaluateJavascript(code, null) }
    }

    // One ticker drives both the clock that hides the controls and the progress we read back.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            js(READ_JS)
            delay(500)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                shownAt = System.currentTimeMillis()
                // While the settings panel is open the arrows belong to its buttons.
                if (settingsOpen) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter -> {
                        js(TOGGLE_JS)
                        true
                    }
                    Key.DirectionRight -> {
                        js(seekJs(10))
                        true
                    }
                    Key.DirectionLeft -> {
                        js(seekJs(-10))
                        true
                    }
                    Key.DirectionDown, Key.Menu -> {
                        settingsOpen = true
                        true
                    }
                    Key.DirectionUp -> {
                        shownAt = System.currentTimeMillis()
                        true
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    // HTML5 video in a WebView needs a chrome client on several OEM builds, or the
                    // media pipeline never gets a surface to draw on.
                    webChromeClient = WebChromeClient()
                    // Their chrome stays exactly as YouTube draws it; ours steps out of its way.
                    webViewClient = WebViewClient()
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onProgress(posMs: Long, durMs: Long, state: Int) {
                                positionMs = posMs
                                durationMs = durMs
                                playing = state == 1
                                if (state == 1) started = true
                            }

                            @JavascriptInterface
                            fun onSettings(qualitiesCsv: String, rate: Float, isMuted: Boolean) {
                                if (qualitiesCsv.isNotBlank()) {
                                    qualities = qualitiesCsv.split(",").filter { it.isNotBlank() }
                                }
                                speed = rate
                                muted = isMuted
                            }

                            @JavascriptInterface
                            fun onError(text: String) {
                                errorText = explain(text)
                            }
                        },
                        "BtvBridge"
                    )
                    // A top level embed navigation carries no referer of its own, and YouTube then
                    // answers 152; the header is what identifies the app that is embedding.
                    loadUrl(embedUrl(video.id), mapOf("Referer" to "$EMBED_ORIGIN/"))
                    webView = this
                }
            }
        )

        // Our title and Back step out once the video is playing, so they never sit on top of
        // YouTube's own title; DOWN brings them back.
        if (!started || controlsVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPillButton(
                    label = "Back",
                    onClick = onBack,
                    modifier = Modifier.focusRequester(anchor)
                )
                Column(modifier = Modifier.width(620.dp)) {
                    Text(
                        text = video.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = video.channel,
                        color = LiquidPalette.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (controlsVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xCC0B1220))
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = clock(positionMs) + "  /  " + clock(durationMs),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "OK play/pause    \u25C0 10s    \u25B6 10s    \u25BC / MENU settings",
                        color = LiquidPalette.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                // Progress bar, drawn by us at the bottom so it is visible whenever controls are.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0x55FFFFFF))
                ) {
                    val fraction = if (durationMs > 0) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(LiquidPalette.GoldAccent)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPillButton(
                        label = if (playing) "\u23F8 Pause" else "\u25B6 Play",
                        onClick = { js(TOGGLE_JS) }
                    )
                    GlassPillButton(label = "\u25C0\u25C0 10s", onClick = { js(seekJs(-10)) })
                    GlassPillButton(label = "10s \u25B6\u25B6", onClick = { js(seekJs(10)) })
                    GlassPillButton(
                        label = "\u2699 Settings",
                        primary = settingsOpen,
                        onClick = { settingsOpen = !settingsOpen }
                    )
                }
                if (settingsOpen) {
                    // Player settings panel: every row really drives the embedded player.
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                label = "Speed: " + speed + "x",
                                modifier = Modifier.focusRequester(settingsFocus),
                                onClick = {
                                    val next = when (speed) {
                                        1f -> 1.25f
                                        1.25f -> 1.5f
                                        1.5f -> 2f
                                        2f -> 0.5f
                                        else -> 1f
                                    }
                                    speed = next
                                    js(speedJs(next))
                                }
                            )
                            GlassPillButton(
                                label = "Quality: " + qualityLabel,
                                onClick = {
                                    val options = listOf("auto") + qualities
                                    val next = options[(options.indexOf(qualityLabel) + 1) % options.size]
                                    qualityLabel = next
                                    js(qualityJs(next))
                                }
                            )
                            GlassPillButton(
                                label = if (captionsOn) "Captions: on" else "Captions: off",
                                onClick = {
                                    captionsOn = !captionsOn
                                    js(captionsJs(captionsOn))
                                }
                            )
                            GlassPillButton(
                                label = if (muted) "Sound: muted" else "Sound: on",
                                onClick = {
                                    muted = !muted
                                    js(muteJs(muted))
                                }
                            )
                            GlassPillButton(
                                label = "Close settings",
                                onClick = {
                                    settingsOpen = false
                                    shownAt = System.currentTimeMillis()
                                }
                            )
                        }
                    }
                }
            }
        }

        errorText?.let { msg ->
            GlassSurface(
                shape = RoundedCornerShape(18.dp),
                strong = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
                    .width(560.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "YouTube refused this video",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = msg, color = LiquidPalette.GoldAccent, fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * The address the player page is loaded under, and the referer YouTube sees. It must not be
 * youtube.com: a page claiming to be youtube.com that embeds a youtube.com player is rejected as an
 * invalid embed context (error 152). Our own app id is what a normal embedding site would send.
 */
private const val EMBED_ORIGIN = "https://com.btvplayer.tv"

private fun embedUrl(videoId: String): String =
    "https://www.youtube.com/embed/$videoId" +
        "?autoplay=1&playsinline=1&controls=0&rel=0&modestbranding=1&iv_load_policy=3" +
        "&enablejsapi=1&origin=$EMBED_ORIGIN"

private const val PLAYER = "document.getElementById('movie_player')"

private const val TOGGLE_JS =
    "(function(){var p=$PLAYER;if(!p)return;var s=p.getPlayerState?p.getPlayerState():-1;" +
        "if(s===1){p.pauseVideo();}else{p.playVideo();}})()"

private fun seekJs(delta: Int): String =
    "(function(){var p=$PLAYER;if(!p||!p.getCurrentTime)return;var t=p.getCurrentTime()+($delta);" +
        "if(t<0)t=0;p.seekTo(t,true);})()"

/** Reads the player's clock and state back into Compose so our bar can show them. */
private const val READ_JS =
    "(function(){var p=$PLAYER;if(!p)return;" +
        "var t=p.getCurrentTime?p.getCurrentTime():0;var d=p.getDuration?p.getDuration():0;" +
        "var s=p.getPlayerState?p.getPlayerState():-1;" +
        "BtvBridge.onProgress(Math.round(t*1000),Math.round(d*1000),s);" +
        "var q=p.getAvailableQualityLevels?p.getAvailableQualityLevels():[];" +
        "BtvBridge.onSettings(q.join(','),p.getPlaybackRate?p.getPlaybackRate():1,p.isMuted?p.isMuted():false);" +
        "var e=document.querySelector('.ytp-error');if(e&&e.innerText){BtvBridge.onError(e.innerText);}})()"

private fun speedJs(rate: Float): String =
    "(function(){var p=$PLAYER;if(p&&p.setPlaybackRate)p.setPlaybackRate($rate);})()"

private fun qualityJs(quality: String): String =
    if (quality == "auto") {
        "(function(){var p=$PLAYER;if(p&&p.setPlaybackQualityRange)p.setPlaybackQualityRange('tiny','highres');})()"
    } else {
        "(function(){var p=$PLAYER;if(p&&p.setPlaybackQualityRange)p.setPlaybackQualityRange('$quality','$quality');" +
            "if(p&&p.setPlaybackQuality)p.setPlaybackQuality('$quality');})()"
    }

private fun captionsJs(on: Boolean): String =
    if (on) {
        "(function(){var p=$PLAYER;if(!p)return;if(p.loadModule)p.loadModule('captions');" +
            "if(p.setOption)p.setOption('captions','track',{});})()"
    } else {
        "(function(){var p=$PLAYER;if(p&&p.unloadModule)p.unloadModule('captions');})()"
    }

private fun muteJs(mute: Boolean): String =
    if (mute) "(function(){var p=$PLAYER;if(p&&p.mute)p.mute();})()"
    else "(function(){var p=$PLAYER;if(p&&p.unMute)p.unMute();})()"

private fun clock(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** YouTube's own words for a refused video, in a sentence he can act on. */
private fun explain(text: String): String {
    val code = Regex("\\d{2,3}").find(text)?.value ?: ""
    return when (code) {
        "2" -> "The video id was rejected (2)."
        "5" -> "The player could not play this in HTML5 (5)."
        "100" -> "This video does not exist or is private (100)."
        "101", "150" -> "The owner does not allow this video to play outside YouTube (101/150)."
        "152" -> "YouTube rejected the embed address (152)."
        "153" -> "YouTube could not tell which app is playing the video (153)."
        else -> text.replace(Regex("\\s+"), " ").trim().take(120)
    }
}
