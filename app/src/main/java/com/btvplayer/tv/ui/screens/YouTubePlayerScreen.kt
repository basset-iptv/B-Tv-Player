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

    // Controls show on any key press, and DOWN keeps them up until UP.
    var pinned by remember { mutableStateOf(false) }
    var shownAt by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(0L) }
    val controlsVisible = pinned || now - shownAt < 4_000

    val anchor = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { anchor.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(30)
        }
    }
    BackHandler(enabled = true) { onBack() }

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
                    Key.DirectionDown -> {
                        pinned = true
                        true
                    }
                    Key.DirectionUp -> {
                        pinned = false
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
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            // YouTube draws its own title bar and gradient; ours is above it, so
                            // hide theirs instead of stacking two.
                            view?.evaluateJavascript(HIDE_YOUTUBE_CHROME_JS, null)
                        }
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onProgress(posMs: Long, durMs: Long, state: Int) {
                                positionMs = posMs
                                durationMs = durMs
                                playing = state == 1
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

        // Header: what is playing, and the way out. Shown with the controls.
        if (controlsVisible) {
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
                    .padding(horizontal = 22.dp, vertical = 18.dp),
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (playing) "OK pause    ◀ 10s    ▶ 10s    UP hide" else "OK play    ◀ 10s    ▶ 10s    UP hide",
                        color = LiquidPalette.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                // Progress bar, drawn by us so it is visible whenever the controls are.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0x55FFFFFF))
                ) {
                    val fraction = if (durationMs > 0) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(LiquidPalette.GoldAccent)
                    )
                }
            }
        }

        errorText?.let { msg ->
            GlassSurface(
                shape = RoundedCornerShape(18.dp),
                strong = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        "var e=document.querySelector('.ytp-error');if(e&&e.innerText){BtvBridge.onError(e.innerText);}})()"

/** YouTube's own top chrome would sit under ours, so it is hidden rather than stacked. */
private const val HIDE_YOUTUBE_CHROME_JS =
    "(function(){var s=document.createElement('style');" +
        "s.innerHTML='.ytp-chrome-top,.ytp-gradient-top,.ytp-pause-overlay,.ytp-title,.ytp-share-button," +
        ".ytp-watch-later-button,.ytp-cards-teaser,.ytp-ce-element{display:none !important}';" +
        "document.head.appendChild(s);})()"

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
