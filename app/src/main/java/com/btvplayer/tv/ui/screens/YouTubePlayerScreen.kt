package com.btvplayer.tv.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                    Key.Back -> {
                        onBack()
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
                        },
                        "BtvBridge"
                    )
                    loadDataWithBaseURL(
                        "https://www.youtube.com",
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
            GlassPillButton(label = "Back", onClick = onBack)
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

/** The embedded player, driven by our own keys through the IFrame API. */
private fun embedHtml(videoId: String): String = """
<!DOCTYPE html>
<html><head><meta name="viewport" content="width=device-width, initial-scale=1">
<style>
  html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}
  #player{position:absolute;top:0;left:0;width:100%;height:100%}
</style></head>
<body>
<div id="player"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var player = null;
function onYouTubeIframeAPIReady() {
  player = new YT.Player('player', {
    videoId: '$videoId',
    playerVars: { autoplay: 1, controls: 0, rel: 0, playsinline: 1, modestbranding: 1, iv_load_policy: 3 },
    events: {
      'onReady': function (e) { e.target.playVideo(); },
      'onStateChange': function (e) { try { BtvBridge.onState('' + e.data); } catch (err) {} },
      'onError': function (e) { try { BtvBridge.onError('' + e.data); } catch (err) {} }
    }
  });
}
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
    "153" -> "YouTube wants a referer header (153)."
    else -> "YouTube error $code"
}
