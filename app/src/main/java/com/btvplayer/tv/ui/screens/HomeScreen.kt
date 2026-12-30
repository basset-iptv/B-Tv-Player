package com.btvplayer.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.btvplayer.tv.data.CachedCatalog
import com.btvplayer.tv.data.HomeSection
import com.btvplayer.tv.data.MatchItem
import com.btvplayer.tv.data.MatchStatus
import com.btvplayer.tv.data.MediaItem
import com.btvplayer.tv.data.PickedMatch
import com.btvplayer.tv.data.WatchProgress
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.MainTab
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.i18n.matchLeagueName
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette

@Composable
fun HomeScreen(
    strings: AppStrings,
    hasPlaylist: Boolean,
    catalog: CachedCatalog,
    watchHistory: List<WatchProgress>,
    liveMatches: List<MatchItem>,
    onNavigate: (MainTab) -> Unit,
    onOpenSetup: () -> Unit,
    onLoadDemo: () -> Unit,
    onResumeItem: (WatchProgress) -> Unit,
    pickedMatches: List<PickedMatch> = emptyList(),
    habitOrder: List<String> = emptyList(),
    favorites: Set<String> = emptySet(),
    onPlayChannel: (MediaItem) -> Unit = {},
    onPlayMovie: (MediaItem) -> Unit = {},
    homeSectionOrder: List<HomeSection> = HomeSection.defaultOrder,
    hiddenHomeSections: List<HomeSection> = emptyList()
) {
    val featuredMatch = liveMatches.firstOrNull { it.status == MatchStatus.LIVE }
        ?: liveMatches.firstOrNull()
    val favoriteChannels = catalog.liveChannels.filter { favorites.contains(it.id) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val sections = run {
            val base = if (homeSectionOrder.isEmpty()) HomeSection.defaultOrder else homeSectionOrder
            val complete = base + HomeSection.defaultOrder.filterNot { base.contains(it) }
            complete.filterNot { hiddenHomeSections.contains(it) }
        }

        sections.forEach { section ->
            when (section) {
                HomeSection.HERO -> {
        // Hero Liquid Glass Card
        item {
            GlassSurface(
                shape = RoundedCornerShape(32.dp),
                strong = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0x457C3AED), Color(0x180EA5E9), Color(0x30F97316))
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // His match ticker: one compact strip at the top of the hero, small pills, so it
                    // never takes the room the YouTube tile and the rest of the page need.
                    if (pickedMatches.isNotEmpty()) {
                        // Fixed height so the hero measures the same every time it scrolls back into
                        // view; a strip that grows or shrinks is what left the banner half shown.
                        LazyRow(
                            modifier = Modifier.height(58.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(pickedMatches, key = { it.id }) { pick ->
                                MatchTickerPill(
                                    strings = strings,
                                    match = pick.toMatchItem(),
                                    onClick = { onNavigate(MainTab.SPORTS) }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (hasPlaylist) strings.appName else strings.noSubscriptionTitle,
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (hasPlaylist) {
                                "${strings.channelsCount(catalog.liveChannels.size)}  •  ${strings.moviesCount(catalog.movies.size)}  •  ${strings.seriesCount(catalog.series.size)}"
                            } else {
                                strings.noSubscriptionSub
                            },
                            color = LiquidPalette.TextSecondary,
                            fontSize = 14.sp,
                            maxLines = 2
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            if (hasPlaylist) {
                                GlassPillButton(
                                    label = strings.watchNow,
                                    primary = true,
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = { onNavigate(MainTab.LIVE) }
                                )
                                GlassPillButton(
                                    label = strings.addSubscription,
                                    icon = Icons.Rounded.Add,
                                    onClick = onOpenSetup
                                )
                            } else {
                                GlassPillButton(
                                    label = strings.addSubscription,
                                    primary = true,
                                    icon = Icons.Rounded.Add,
                                    onClick = onOpenSetup
                                )
                                GlassPillButton(
                                    label = strings.loadDemo,
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = onLoadDemo
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Favourite channels: the same starred channels Live TV shows, right where
                        // he asked for them (the match card that used to sit here is gone).
                        GlassFocusCard(
                            onClick = { onNavigate(MainTab.LIVE) },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.width(228.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = LiquidPalette.GoldAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = strings.favorites,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (favoriteChannels.isEmpty()) {
                                    Text(
                                        text = strings.favoritesEmptyHint,
                                        color = LiquidPalette.TextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    favoriteChannels.take(3).forEach { ch ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (ch.channelNumber > 0) ch.channelNumber.toString() else "•",
                                                color = LiquidPalette.TextMuted,
                                                fontSize = 10.sp
                                            )
                                            Text(
                                                text = ch.title,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // YouTube slot. The YouTube section itself is the next round of work; until
                        // then this opens the YouTube app on the box rather than being a dead tile.
                        val ctx = LocalContext.current
                        GlassFocusCard(
                            onClick = {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://www.youtube.com")
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.width(150.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFE53935)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = strings.youtubeSlot,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.comingSoon,
                                    color = LiquidPalette.TextMuted,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
}   // inner Row: text block + featured card
                }       // hero Column
            }
        }

                }
                HomeSection.QUICK -> {
        // Quick Access Tiles
        item {
            Text(
                text = strings.quickAccess,
                color = LiquidPalette.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickGlassTile(
                    title = strings.tabLive,
                    subtitle = strings.channelsCount(catalog.liveChannels.size),
                    icon = Icons.Rounded.LiveTv,
                    tint = Color(0xFF38BDF8),
                    onClick = { onNavigate(MainTab.LIVE) },
                    modifier = Modifier.weight(1f)
                )
                QuickGlassTile(
                    title = "${strings.tabMovies} & ${strings.tabSeries}",
                    subtitle = "${catalog.movies.size + catalog.series.size}",
                    icon = Icons.Rounded.Movie,
                    tint = Color(0xFFA78BFA),
                    onClick = { onNavigate(MainTab.MOVIES) },
                    modifier = Modifier.weight(1f)
                )
                QuickGlassTile(
                    title = strings.favoriteChannels,
                    subtitle = if (favoriteChannels.isEmpty()) {
                        strings.favoriteChannelsEmpty
                    } else {
                        "${favoriteChannels.size}"
                    },
                    icon = Icons.Rounded.Star,
                    tint = Color(0xFFFACC15),
                    onClick = { onNavigate(MainTab.LIVE) },
                    modifier = Modifier.weight(1f)
                )
                QuickGlassTile(
                    title = strings.tabRadio,
                    subtitle = strings.radioTitle,
                    icon = Icons.Rounded.Radio,
                    tint = Color(0xFFFB923C),
                    onClick = { onNavigate(MainTab.RADIO) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (favoriteChannels.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favoriteChannels.take(14), key = { it.id }) { channel ->
                        GlassFocusCard(
                            onClick = { onPlayChannel(channel) },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.width(150.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x2BFFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (channel.logoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = channel.logoUrl,
                                            contentDescription = channel.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.LiveTv,
                                            contentDescription = channel.title,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = channel.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

                }
                HomeSection.TONIGHT -> {
        // "سهرة اليوم": the best-rated films the playlist actually carries. It only appears when the
        // provider gives ratings, because a row of made-up scores would be worse than no row.
        val tonight = catalog.movies
            .mapNotNull { movie ->
                val score = movie.rating.trim().toFloatOrNull()
                if (score != null) movie to score else null
            }
            .sortedByDescending { it.second }
            .take(12)
            .map { it.first }
        if (tonight.size >= 3) {
            item {
                Text(
                    text = strings.tonight,
                    color = LiquidPalette.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tonight, key = { it.id }) { movie ->
                        GlassFocusCard(
                            onClick = { onPlayMovie(movie) },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.width(150.dp)
                        ) {
                            Column(modifier = Modifier.padding(9.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x2BFFFFFF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (movie.logoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = movie.logoUrl,
                                            contentDescription = movie.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Movie,
                                            contentDescription = movie.title,
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xB3000000))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "★ ${movie.rating}",
                                            color = LiquidPalette.GoldAccent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = movie.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (movie.year.isNotBlank()) {
                                    Text(
                                        text = movie.year,
                                        color = LiquidPalette.TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

                }
                HomeSection.CONTINUE -> {
        // Continue watching, ordered by what he usually opens at this time of day, then recency.
        val orderedHistory = if (habitOrder.isEmpty()) {
            watchHistory
        } else {
            watchHistory.sortedWith(
                compareBy(
                    { prog ->
                        val idx = habitOrder.indexOf(prog.itemId)
                        if (idx < 0) habitOrder.size else idx
                    },
                    { -it.updatedAtMs }
                )
            )
        }
        if (orderedHistory.isNotEmpty()) {
            item {
                Text(
                    text = strings.continueWatching,
                    color = LiquidPalette.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(orderedHistory.take(10), key = { it.itemId }) { prog ->
                        val ratio = if (prog.durationMs > 0L) {
                            (prog.positionMs.toFloat() / prog.durationMs.toFloat()).coerceIn(0.05f, 1f)
                        } else 0.1f
                        GlassFocusCard(
                            onClick = { onResumeItem(prog) },
                            modifier = Modifier.width(170.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0x33FFFFFF)),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    if (prog.logoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = prog.logoUrl,
                                            contentDescription = prog.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x55FFFFFF))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(ratio)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = prog.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }                }
            }
        }

    }
}

/**
 * One match in the home ticker: a glass pill with both badges, the score while it is playing and
 * the kickoff time when it is not. The cup keeps its own name so a cup tie never reads as a league game.
 */
@Composable
private fun MatchTickerPill(
    strings: AppStrings,
    match: MatchItem,
    onClick: () -> Unit
) {
    GlassFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        highlighted = match.status == MatchStatus.LIVE,
        modifier = Modifier.width(196.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.matchLeagueName(match),
                    color = LiquidPalette.TextSecondary,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (match.status) {
                        MatchStatus.LIVE -> "● ${strings.liveBadge} ${match.minuteLabel}"
                        MatchStatus.FINISHED -> strings.finishedBadge
                        MatchStatus.UPCOMING -> match.displayTime.ifBlank { strings.upcomingBadge }
                    },
                    color = when (match.status) {
                        MatchStatus.LIVE -> LiquidPalette.EmeraldLive
                        MatchStatus.FINISHED -> LiquidPalette.TextMuted
                        MatchStatus.UPCOMING -> LiquidPalette.GoldAccent
                    },
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TeamBadge(name = match.homeTeam, badge = match.homeBadge, size = 18)
                Text(
                    text = match.homeTeam,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (match.homeScore != null && match.awayScore != null) {
                        "${match.homeScore} - ${match.awayScore}"
                    } else {
                        "VS"
                    },
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x2BFFFFFF))
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                )
                Text(
                    text = match.awayTeam,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
                TeamBadge(name = match.awayTeam, badge = match.awayBadge, size = 18)
            }
        }
    }
}

/** A club badge, with the club's first letter standing in when the feed has no logo for it. */
@Composable
private fun TeamBadge(name: String, badge: String, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(0x2BFFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        if (badge.isNotBlank()) {
            AsyncImage(
                model = badge,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size((size - 4).dp)
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                color = Color.White,
                fontSize = (size / 2.4).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuickGlassTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.22f), Color.Transparent)))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.28f))
                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = LiquidPalette.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
