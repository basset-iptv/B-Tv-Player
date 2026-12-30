package com.btvplayer.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.btvplayer.tv.player.TvPlayerManager
import coil.compose.AsyncImage
import com.btvplayer.tv.data.MediaItem
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.GlassTextField
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette

@Composable
fun LiveTvScreen(
    strings: AppStrings,
    channels: List<MediaItem>,
    allCategories: List<String> = emptyList(),
    playerManager: TvPlayerManager? = null,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onPlayFullscreen: (MediaItem, List<MediaItem>) -> Unit,
    onOpenSetup: () -> Unit,
    initialCategory: String? = null,
    categoryRequestId: Int = 0
) {
    if (channels.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassSurface(shape = RoundedCornerShape(30.dp), strong = true) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                    Text(strings.noSubscriptionTitle, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    GlassPillButton(label = strings.addSubscription, primary = true, onClick = onOpenSetup)
                }
            }
        }
        return
    }

    // Split each channel's category once per catalog instead of on every keystroke / recomposition.
    val categoryParts = remember(channels) {
        val map = HashMap<String, List<String>>(channels.size * 2)
        for (ch in channels) {
            map[ch.id] = ch.category.split(" / ").map { it.trim() }.filter { it.isNotBlank() }
        }
        map
    }
    val categories = remember(channels, allCategories, strings.all, strings.favorites) {
        val fromCatalog = (allCategories + categoryParts.values.flatten())
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        listOf(strings.all, strings.favorites) + fromCatalog
    }
    var selectedCategory by remember { mutableStateOf(strings.all) }
    // A category the app was opened on (the Favorites tile on Home). The id changes on every
    // request so tapping the tile twice in a row lands on Favorites both times.
    LaunchedEffect(categoryRequestId, initialCategory) {
        if (initialCategory != null) selectedCategory = initialCategory
    }
    var search by remember { mutableStateOf("") }

    val filtered = remember(channels, selectedCategory, search, favorites, categoryParts) {
        channels.filter { ch ->
            val catOk = when (selectedCategory) {
                strings.all -> true
                strings.favorites -> favorites.contains(ch.id)
                else -> categoryParts[ch.id]?.contains(selectedCategory) == true
            }
            val searchOk = search.isBlank() || ch.title.contains(search, ignoreCase = true)
            catOk && searchOk
        }
    }

    var focusedChannel by remember(filtered) { mutableStateOf(filtered.firstOrNull()) }
    var previewChannel by remember { mutableStateOf<MediaItem?>(null) }
    // D-pad gestures: one press = mini player, double press = fullscreen, long press = favourite
    var lastPressMs by remember { mutableStateOf(0L) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Categories Column
        GlassSurface(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .width(160.dp)
                .fillMaxHeight()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(categories) { cat ->
                    val selected = cat == selectedCategory
                    GlassFocusCard(
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(16.dp),
                        highlighted = selected,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = cat,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Channel List Column
        GlassSurface(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                var searchEditing by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .onPreviewKeyEvent { ev ->
                            val ok = ev.key == Key.DirectionCenter || ev.key == Key.Enter
                            if (ok && ev.type == KeyEventType.KeyDown) {
                                searchEditing = true
                                true
                            } else {
                                false
                            }
                        }
                ) {
                    GlassTextField(
                        label = "",
                        value = search,
                        onValueChange = { search = it },
                        placeholder = strings.searchHint,
                        readOnly = !searchEditing,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id }) { ch ->
                        val isFav = favorites.contains(ch.id)
                        val isSel = focusedChannel?.id == ch.id
                        var pressedAt by remember(ch.id) { mutableStateOf(0L) }
                        GlassFocusCard(
                            onClick = {
                                focusedChannel = ch
                                if (previewChannel?.id == ch.id) {
                                    // second press on the channel already in the mini player: fullscreen
                                    onPlayFullscreen(ch, filtered)
                                } else {
                                    // first press: play it in the mini player
                                    previewChannel = ch
                                    playerManager?.playVideo(ch.streamUrl, live = true)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            highlighted = isSel,
                            modifier = Modifier
                                .fillMaxWidth()
                                // Preview phase so the press is handled before the card's own click,
                                // which is what made a held D-pad press never reach the favourite toggle.
                                .onPreviewKeyEvent { ev ->
                                    if (ev.key != Key.DirectionCenter && ev.key != Key.Enter) {
                                        false
                                    } else if (ev.type == KeyEventType.KeyDown) {
                                        if (pressedAt == 0L) pressedAt = System.currentTimeMillis()
                                        false
                                    } else if (ev.type == KeyEventType.KeyUp) {
                                        val held = if (pressedAt == 0L) 0L else System.currentTimeMillis() - pressedAt
                                        pressedAt = 0L
                                        if (held >= 600L) {
                                            // long press: toggle favourite and swallow the click
                                            onToggleFavorite(ch.id)
                                            true
                                        } else {
                                            false
                                        }
                                    } else {
                                        false
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${ch.channelNumber}",
                                    color = LiquidPalette.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(26.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x28FFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (ch.logoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = ch.logoUrl,
                                            contentDescription = ch.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(3.dp)
                                        )
                                    } else {
                                        Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.title,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ch.nowPlaying.isNotBlank()) {
                                        Text(
                                            text = ch.nowPlaying,
                                            color = LiquidPalette.TextSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isFav) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = LiquidPalette.GoldAccent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Info / Launch Preview Column
        val sel = focusedChannel
        if (sel != null) {
            GlassSurface(
                shape = RoundedCornerShape(28.dp),
                strong = true,
                modifier = Modifier
                    .width(310.dp)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0x45000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewChannel?.id == sel.id && playerManager != null) {
                            AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = playerManager.player; useController = false } }, modifier = Modifier.fillMaxSize())
                        } else if (sel.logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = sel.logoUrl,
                                contentDescription = sel.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(72.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(Color(0xCCEF4444))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(strings.liveBadge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(sel.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                    Text(sel.category, color = LiquidPalette.TextSecondary, fontSize = 12.sp)

                    if (sel.nowPlaying.isNotBlank()) {
                        Text(sel.nowPlaying, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (sel.nextPlaying.isNotBlank()) {
                        Text(sel.nextPlaying, color = LiquidPalette.TextMuted, fontSize = 11.sp)
                    }

                    Spacer(Modifier.weight(1f))

                    GlassPillButton(
                        label = strings.watchNow,
                        primary = true,
                        icon = Icons.Rounded.Fullscreen,
                        onClick = { onPlayFullscreen(sel, filtered) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlassPillButton(
                        label = strings.favorites,
                        icon = if (favorites.contains(sel.id)) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        onClick = { onToggleFavorite(sel.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
