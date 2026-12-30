package com.btvplayer.tv.ui.screens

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
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
    homeSectionOrder: List<HomeSection> = HomeSection.defaultOrder,
    hiddenHomeSections: List<HomeSection> = emptyList()
) {
    val featuredMatch = liveMatches.firstOrNull { it.status == MatchStatus.LIVE }
        ?: liveMatches.firstOrNull()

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0x457C3AED), Color(0x180EA5E9), Color(0x30F97316))
                            )
                        )
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x24FFFFFF))
                                .border(1.dp, Color(0x36FFFFFF), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(LiquidPalette.EmeraldLive)
                            )
                            Text(
                                text = "iOS 27 Liquid Glass • Android TV",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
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

                    if (featuredMatch != null) {
                        Spacer(Modifier.width(20.dp))
                        GlassFocusCard(
                            onClick = { onNavigate(MainTab.SPORTS) },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.width(220.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.matchLeagueName(featuredMatch),
                                        color = LiquidPalette.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = if (featuredMatch.status == MatchStatus.LIVE) {
                                            "● ${strings.liveBadge} ${featuredMatch.minuteLabel}"
                                        } else featuredMatch.displayTime,
                                        color = if (featuredMatch.status == MatchStatus.LIVE) LiquidPalette.EmeraldLive else LiquidPalette.GoldAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = featuredMatch.homeTeam,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (featuredMatch.homeScore != null && featuredMatch.awayScore != null) {
                                            "${featuredMatch.homeScore} - ${featuredMatch.awayScore}"
                                        } else "VS",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0x2BFFFFFF))
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                    Text(
                                        text = featuredMatch.awayTeam,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                                    )
                                }
                            }
                        }
                    }
                }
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
                    title = strings.tabSports,
                    subtitle = strings.sportsSub.take(28),
                    icon = Icons.Rounded.SportsSoccer,
                    tint = LiquidPalette.EmeraldLive,
                    onClick = { onNavigate(MainTab.SPORTS) },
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

                }
                HomeSection.CONTINUE -> {
        // Continue Watching row
        if (watchHistory.isNotEmpty()) {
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
                    items(watchHistory.take(10), key = { it.itemId }) { prog ->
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
