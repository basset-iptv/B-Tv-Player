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
 * YouTube playback, through YouTube's own official embedded player and nothing else.
 *
 * The page is YouTube's embed page, opened as the page itself rather than inside a wrapper document
 * we write. The wrapper was where a zero-height player box came from, and YouTube's own page lays
 * its player out. We only drive it: the remote calls the player element the page itself exposes.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayerScreen(
    video: YtVideo,
    onBack: () -> Unit
) {
    var errorText by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var diag by remember { mutableStateOf("waiting") }
    var viewSize by remember { mutableStateOf("view=?") }

    // Focus has to sit inside this screen or the remote's keys go nowhere: the WebView is not
    // focusable, so the Back control is the anchor, and Back leaves the player and nothing else.
    val anchor = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { anchor.requestFocus() }.isSuccess) return@LaunchedEffect
            kotlinx.coroutines.delay(30)
        }
    }
    BackHandler(enabled = true) { onBack() }

    fun js(code: String) {
        runCatching { webView?.evaluateJavascript(code, null) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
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
                    // HTML5 video in a WebView needs a chrome client on several OEM builds, or the
                    // media pipeline never gets a surface to draw on.
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            view?.evaluateJavascript(PROBE_JS, null)
                        }
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onDiag(text: String) {
                                diag = text
                            }

                            @JavascriptInterface
                            fun onError(text: String) {
                                errorText = explain(text)
                            }
                        },
                        "BtvBridge"
                    )
                    loadUrl(embedUrl(video.id))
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

        // Temporary: what the player actually reports (its state, the box it got, the decoded video
        // and any error text), so a photo of the screen is evidence rather than a guess.
        Text(
            text = viewSize + "  " + diag,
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

/** Reports the player's own numbers so a black screen can be diagnosed from one photo. */
private const val PROBE_JS = """
(function(){
  if (window.__btvProbe) return;
  window.__btvProbe = setInterval(function(){
    try {
      var p = document.getElementById('movie_player');
      if (!p) { BtvBridge.onDiag('no-player'); return; }
      var v = document.querySelector('video');
      var st = p.getPlayerState ? p.getPlayerState() : -1;
      var msg = 'state=' + st + ' box=' + p.clientWidth + 'x' + p.clientHeight +
        ' video=' + (v ? (v.videoWidth + 'x' + v.videoHeight) : 'none') +
        ' frame=' + (v && v.getVideoPlaybackQuality ? v.getVideoPlaybackQuality().totalVideoFrames : '?');
      BtvBridge.onDiag(msg);
      var err = document.querySelector('.ytp-error');
      if (err && err.innerText) BtvBridge.onError(err.innerText);
    } catch (e) {}
  }, 1500);
})();
"""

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
