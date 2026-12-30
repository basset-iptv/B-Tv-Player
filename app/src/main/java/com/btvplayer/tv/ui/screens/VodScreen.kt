package com.btvplayer.tv.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.btvplayer.tv.data.MediaItem
import com.btvplayer.tv.data.MediaType
import com.btvplayer.tv.data.SeriesEpisode
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.GlassTextField
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette

@Composable
fun VodScreen(
    strings: AppStrings,
    items: List<MediaItem>,
    isSeries: Boolean,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onPlayMovie: (MediaItem) -> Unit,
    onLoadSeriesEpisodes: suspend (String) -> List<SeriesEpisode>,
    onPlayEpisode: (MediaItem, SeriesEpisode, List<SeriesEpisode>) -> Unit,
    onOpenSetup: () -> Unit
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassSurface(shape = RoundedCornerShape(30.dp), strong = true) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                    Text(strings.noSubscriptionTitle, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    GlassPillButton(label = strings.addSubscription, primary = true, onClick = onOpenSetup)
                }
            }
        }
        return
    }

    var activeSeries by remember { mutableStateOf<MediaItem?>(null) }
    val seriesSel = activeSeries

    if (isSeries && seriesSel != null) {
        SeriesDetailView(
            strings = strings,
            series = seriesSel,
            isFavorite = favorites.contains(seriesSel.id),
            onToggleFavorite = { onToggleFavorite(seriesSel.id) },
            onBack = { activeSeries = null },
            onLoadEpisodes = onLoadSeriesEpisodes,
            onPlayEpisode = { ep, eps -> onPlayEpisode(seriesSel, ep, eps) }
        )
        return
    }

    val categories = remember(items, strings.all, strings.favorites) {
        listOf(strings.all, strings.favorites) + items.map { it.category }.distinct().sorted()
    }
    var selectedCategory by remember { mutableStateOf(strings.all) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(items, selectedCategory, search, favorites) {
        items.filter { it ->
            val catOk = when (selectedCategory) {
                strings.all -> true
                strings.favorites -> favorites.contains(it.id)
                else -> it.category == selectedCategory
            }
            catOk && (search.isBlank() || it.title.contains(search, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { cat ->
                    val sel = cat == selectedCategory
                    GlassPillButton(
                        label = cat,
                        primary = sel,
                        onClick = { selectedCategory = cat }
                    )
                }
            }
            GlassTextField(
                label = "",
                value = search,
                onValueChange = { search = it },
                placeholder = strings.searchHint,
                modifier = Modifier.width(165.dp)
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 165.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(filtered, key = { it.id }) { media ->
                GlassFocusCard(
                    onClick = {
                        if (isSeries) activeSeries = media else onPlayMovie(media)
                    },
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x2BFFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (media.logoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = media.logoUrl,
                                    contentDescription = media.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                            }
                            if (media.rating.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xB3000000))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("★ ${media.rating}", color = LiquidPalette.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = media.title,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = media.category,
                            color = LiquidPalette.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesDetailView(
    strings: AppStrings,
    series: MediaItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onLoadEpisodes: suspend (String) -> List<SeriesEpisode>,
    onPlayEpisode: (SeriesEpisode, List<SeriesEpisode>) -> Unit
) {
    var episodes by remember(series.id) { mutableStateOf<List<SeriesEpisode>>(emptyList()) }
    var loading by remember(series.id) { mutableStateOf(true) }
    var selectedSeason by remember(series.id) { mutableStateOf(1) }

    LaunchedEffect(series.seriesId) {
        loading = true
        val loaded = onLoadEpisodes(series.seriesId)
        episodes = loaded
        selectedSeason = loaded.firstOrNull()?.season ?: 1
        loading = false
    }

    val seasons = remember(episodes) { episodes.map { it.season }.distinct().sorted() }
    val seasonEps = remember(episodes, selectedSeason) { episodes.filter { it.season == selectedSeason } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassSurface(shape = RoundedCornerShape(28.dp), strong = true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(132.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x28FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    if (series.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = series.logoUrl,
                            contentDescription = series.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(series.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    if (series.plot.isNotBlank()) {
                        Text(series.plot, color = LiquidPalette.TextSecondary, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassPillButton(label = strings.back, icon = Icons.Rounded.ArrowBack, onClick = onBack)
                        GlassPillButton(
                            label = strings.favorites,
                            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            onClick = onToggleFavorite
                        )
                    }
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        } else {
            if (seasons.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons) { s ->
                        GlassPillButton(
                            label = strings.season(s),
                            primary = s == selectedSeason,
                            onClick = { selectedSeason = s }
                        )
                    }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(seasonEps, key = { it.id }) { ep ->
                    GlassFocusCard(
                        onClick = { onPlayEpisode(ep, seasonEps) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                Column {
                                    Text("${ep.episodeNum}. ${ep.title}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    if (ep.duration.isNotBlank()) {
                                        Text(ep.duration, color = LiquidPalette.TextMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                            Text(strings.play, color = LiquidPalette.AppleBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
