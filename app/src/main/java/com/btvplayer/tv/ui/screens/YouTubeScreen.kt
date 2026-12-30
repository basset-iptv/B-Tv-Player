package com.btvplayer.tv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.GlassTextField
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette
import com.btvplayer.tv.youtube.YtVideo
import com.btvplayer.tv.youtube.YouTubeClient

/**
 * The YouTube section: our own screens, our own player, never a hand-off to another app. Home and
 * Trending, search, and playback, with the same remote rules as the rest of the app.
 */
@Composable
fun YouTubeScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onPlay: (YtVideo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<YtVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    var retryTick by remember { mutableStateOf(0) }

    // The section owns the remote while it is open: focus starts on a real control in here, and
    // Back leaves one level (the app never closes from inside the section). requestFocus is retried
    // for the frames where the section is composed but not placed yet.
    val firstControl = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { firstControl.requestFocus() }.isSuccess) return@LaunchedEffect
            kotlinx.coroutines.delay(30)
        }
    }
    BackHandler(enabled = true) { onBack() }

    suspend fun loadHome() {
        loading = true
        error = null
        runCatching { YouTubeClient.home() }
            .onSuccess { videos = it; searched = false }
            .onFailure { error = it.message ?: "YouTube did not answer" }
        loading = false
    }

    LaunchedEffect(retryTick) { if (query.trim().isEmpty()) loadHome() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1220))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassPillButton(
                label = strings.back,
                onClick = onBack,
                modifier = Modifier.focusRequester(firstControl)
            )
            Text(
                text = strings.youtubeTitle,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.width(420.dp)) {
                GlassTextField(
                    label = strings.youtubeSearch,
                    value = query,
                    onValueChange = { query = it },
                    placeholder = strings.youtubeSearchHint
                )
            }
            GlassPillButton(
                label = strings.youtubeSearch,
                onClick = {
                    if (query.trim().isEmpty()) {
                        loading = true
                        error = null
                        runCatching { }
                    } else {
                        searched = true
                    }
                }
            )
        }

        // Search runs on the query, so a keyboard submit or the button both land here.
        LaunchedEffect(query, searched) {
            val q = query.trim()
            if (searched && q.isNotEmpty()) {
                loading = true
                error = null
                runCatching { YouTubeClient.search(q) }
                    .onSuccess { videos = it }
                    .onFailure { error = it.message ?: "YouTube did not answer" }
                loading = false
                searched = false
            }
        }

        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
            error != null -> GlassSurface(
                shape = RoundedCornerShape(20.dp),
                strong = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.youtubeFailed, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(error ?: "", color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                    GlassPillButton(label = strings.youtubeRetry, onClick = { retryTick += 1 })
                }
            }
            videos.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.youtubeEmpty, color = LiquidPalette.TextSecondary, fontSize = 14.sp)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(videos, key = { it.id }) { video ->
                    YouTubeCard(video = video, onClick = { onPlay(video) })
                }
            }
        }
    }
}

@Composable
private fun YouTubeCard(video: YtVideo, onClick: () -> Unit) {
    GlassFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x22FFFFFF))
            ) {
                if (video.thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = video.thumbnail,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (video.duration.isNotBlank()) {
                    Text(
                        text = video.duration,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = video.title,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Text(
                text = listOf(video.channel, video.meta).filter { it.isNotBlank() }.joinToString(" · "),
                color = LiquidPalette.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
