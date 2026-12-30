package com.btvplayer.tv.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

/**
 * YouTube playback. YouTube now refuses direct stream requests from third-party clients (it asks
 * for a bot check even on a home connection), so the video plays through the official embedded
 * player inside our own app: the picture never leaves B-Tv-Player, and the remote drives it through
 * the player's own API rather than us pretending to have a stream.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayerScreen(
    video: YtVideo,
    onBack: () -> Unit
) {
    var errorText by remember { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var diag by remember { mutableStateOf("player: waiting") }
    var viewSize by remember { mutableStateOf("view=?") }

    // Focus has to sit inside this screen or the remote's keys go nowhere: the WebView itself is not
    // focusable, so the Back control is the anchor, and Back leaves the player and nothing else.
    val anchor = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { anchor.requestFocus() }.isSuccess) return@LaunchedEffect
            kotlinx.coroutines.delay(30)
        }
    }
    BackHandler(enabled = true) { onBack() }

    // One line of evidence for the own-player route: ask YouTube for the stream itself and say what
    // it answered. No playback is built on it yet.
    var nativeProbe by remember(video.id) { mutableStateOf("native=?") }
    LaunchedEffect(video.id) {
        nativeProbe = runCatching { com.btvplayer.tv.youtube.YouTubeClient.probe(video.id) }
            .getOrElse { "native=err" }
    }

    fun run(js: String) {
        runCatching { webView?.evaluateJavascript(js, null) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter -> {
                        run("window.btvToggle && window.btvToggle();")
                        paused = !paused
                        true
                    }
                    Key.DirectionRight -> {
                        run("window.btvSeek && window.btvSeek(10);")
                        true
                    }
                    Key.DirectionLeft -> {
                        run("window.btvSeek && window.btvSeek(-10);")
                        true
                    }
                    // Up and down are swallowed too: the player owns every direction key, so focus
                    // cannot step out of this screen into anything drawn behind it.
                    Key.DirectionUp, Key.DirectionDown -> true
                    else -> false
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.BLACK)
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                        viewSize = "view=" + v.width + "x" + v.height
                    }
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    webViewClient = WebViewClient()
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onError(code: String) {
                                errorText = explain(code)
                            }

                            @JavascriptInterface
                            fun onState(state: String) {
                                paused = state == "2" || state == "0"
                            }

                            @JavascriptInterface
                            fun onDiag(text: String) {
                                diag = text
                            }
                        },
                        "BtvBridge"
                    )
                    loadDataWithBaseURL(
                        EMBED_BASE,
                        embedHtml(video.id),
                        "text/html",
                        "utf-8",
                        null
                    )
                    webView = this
                }
            }
        )

        // Header: what is playing, and the way out.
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
            Column(modifier = Modifier.width(520.dp)) {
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

        // Temporary: while the picture is being chased, the corner says what the player actually
        // reports (its state, the box it got, and the decoded video size), so a photo is evidence.
        Text(
            text = viewSize + "  " + diag + "  " + nativeProbe,
            color = Color(0xFF9FB0C7),
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )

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
 * The address the player page is loaded under, and the referer YouTube sees.
 *
 * It must NOT be youtube.com: a page claiming to be youtube.com that embeds a youtube.com iframe
 * is rejected as an invalid embed context, which the player reports as "Error 152" on a black
 * screen for every video. YouTube requires clients of the embedded player to identify themselves
 * through the referer, so we use our own app id as the origin, which is what a normal embedding
 * site would send.
 */
private const val EMBED_ORIGIN = "https://com.btvplayer.tv"
private const val EMBED_BASE = "https://com.btvplayer.tv/"

/** The embedded player, driven by our own keys through the IFrame API. */
private fun embedHtml(videoId: String): String = """
<!DOCTYPE html>
<html><head><meta name="viewport" content="width=device-width, initial-scale=1">
<style>
  html,body{margin:0;padding:0;background:#000;width:100vw;height:100vh;overflow:hidden}
  #player{position:absolute;top:0;left:0;width:100vw;height:100vh}
</style></head>
<body>
<div id="player"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var player = null;
function onYouTubeIframeAPIReady() {
  player = new YT.Player('player', {
    videoId: '$videoId',
    playerVars: {
      autoplay: 1, controls: 0, rel: 0, playsinline: 1, modestbranding: 1, iv_load_policy: 3,
      origin: '$EMBED_ORIGIN', widget_referrer: '$EMBED_ORIGIN'
    },
    events: {
      'onReady': function (e) {
        try { e.target.setSize(window.innerWidth, window.innerHeight); } catch (err) {}
        e.target.playVideo();
      },
      'onStateChange': function (e) { try { BtvBridge.onState('' + e.data); } catch (err) {} },
      'onError': function (e) { try { BtvBridge.onError('' + e.data); } catch (err) {} }
    }
  });
}
window.addEventListener('resize', function () {
  try { if (player && player.setSize) player.setSize(window.innerWidth, window.innerHeight); } catch (err) {}
});
setInterval(function () {
  try {
    var el = document.getElementById('player');
    var v = document.querySelector('video');
    var st = (player && player.getPlayerState) ? player.getPlayerState() : 'none';
    var msg = 'state=' + st + ' win=' + window.innerWidth + 'x' + window.innerHeight +
      ' box=' + el.clientWidth + 'x' + el.clientHeight +
      ' video=' + (v ? (v.videoWidth + 'x' + v.videoHeight) : 'none') +
      ' frame=' + (v && v.getVideoPlaybackQuality ? v.getVideoPlaybackQuality().totalVideoFrames : '?');
    BtvBridge.onDiag(msg);
  } catch (err) {}
}, 1000);
window.btvToggle = function () {
  if (!player || !player.getPlayerState) return;
  var s = player.getPlayerState();
  if (s === 1) { player.pauseVideo(); } else { player.playVideo(); }
};
window.btvSeek = function (delta) {
  if (!player || !player.getCurrentTime) return;
  var t = player.getCurrentTime() + delta;
  player.seekTo(t < 0 ? 0 : t, true);
};
</script>
</body></html>
""".trimIndent()

/** YouTube's error codes, in words he can act on. */
private fun explain(code: String): String = when (code.trim()) {
    "2" -> "The video id was rejected (2)."
    "5" -> "The player could not play this in HTML5 (5)."
    "100" -> "This video does not exist or is private (100)."
    "101", "150" -> "The owner does not allow this video to play outside YouTube (101/150)."
    "152" -> "YouTube rejected the embed address (152)."
    "153" -> "YouTube could not tell which app is playing the video (153)."
    else -> "YouTube error $code"
}
