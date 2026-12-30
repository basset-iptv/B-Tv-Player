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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.LeagueKey
import com.btvplayer.tv.data.MatchItem
import com.btvplayer.tv.data.MatchStatus
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.i18n.matchLeagueName
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.LiquidPalette

@Composable
fun SportsScreen(
    strings: AppStrings,
    selectedLeague: LeagueKey,
    matches: List<MatchItem>,
    reminders: Set<String>,
    loading: Boolean,
    onSelectLeague: (LeagueKey) -> Unit,
    dayOffset: Int,
    onDayChange: (Int) -> Unit,
    onOpenDayPicker: () -> Unit,
    language: AppLanguage,
    onToggleReminder: (MatchItem) -> Unit,
    onRefresh: () -> Unit,
    onTestGoalAlert: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(strings.sportsTitle, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text(strings.sportsSub, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(
                    label = strings.testGoalBtn,
                    icon = Icons.Rounded.SportsSoccer,
                    accentColor = LiquidPalette.EmeraldLive,
                    onClick = onTestGoalAlert
                )
                GlassPillButton(
                    label = strings.refresh,
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh
                )
            }
        }

        // League Filter Pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LeagueKey.values().toList()) { league ->
                GlassPillButton(
                    label = strings.leagueName(league),
                    primary = league == selectedLeague,
                    onClick = { onSelectLeague(league) }
                )
            }
        }

        // Day navigation: yesterday / today / tomorrow, with the date of the day shown
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isArabic = language == AppLanguage.AR
            val dayFormat = java.text.SimpleDateFormat(
                if (isArabic) "EEEE d MMMM" else "EEE d MMMM",
                if (isArabic) java.util.Locale("ar") else java.util.Locale.US
            )
            val dayLabel = dayFormat.format(
                java.util.Date(System.currentTimeMillis() + dayOffset * 86_400_000L)
            )
            GlassPillButton(label = "◀", onClick = { onDayChange((dayOffset - 1).coerceAtLeast(-30)) })
            GlassPillButton(label = dayLabel, primary = true, onClick = onOpenDayPicker)
            GlassPillButton(label = "▶", onClick = { onDayChange((dayOffset + 1).coerceAtMost(30)) })
            if (dayOffset != 0) {
                GlassPillButton(
                    label = if (isArabic) "النهارده" else "Today",
                    onClick = { onDayChange(0) }
                )
            }
        }

        if (loading && matches.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
        } else if (matches.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.noData, color = LiquidPalette.TextSecondary, fontSize = 15.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(matches, key = { it.id }) { match ->
                    MatchGlassCard(
                        strings = strings,
                        match = match,
                        reminderOn = reminders.contains(match.id),
                        onToggleReminder = { onToggleReminder(match) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchGlassCard(
    strings: AppStrings,
    match: MatchItem,
    reminderOn: Boolean,
    onToggleReminder: () -> Unit
) {
    GlassFocusCard(
        onClick = onToggleReminder,
        shape = RoundedCornerShape(24.dp),
        highlighted = match.status == MatchStatus.LIVE || reminderOn,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.matchLeagueName(match),
                    color = LiquidPalette.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                val statusText = when (match.status) {
                    MatchStatus.LIVE -> "● ${strings.liveBadge} ${match.minuteLabel}"
                    MatchStatus.FINISHED -> strings.finishedBadge
                    MatchStatus.UPCOMING -> "${strings.upcomingBadge} • ${match.displayTime}"
                }
                val statusColor = when (match.status) {
                    MatchStatus.LIVE -> LiquidPalette.EmeraldLive
                    MatchStatus.FINISHED -> LiquidPalette.TextMuted
                    MatchStatus.UPCOMING -> LiquidPalette.GoldAccent
                }
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamChip(name = match.homeTeam, badgeUrl = match.homeBadge, modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .clip(CircleShape)
                        .background(Color(0x28FFFFFF))
                        .border(1.dp, Color(0x36FFFFFF), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (match.homeScore != null && match.awayScore != null) {
                            "${match.homeScore} - ${match.awayScore}"
                        } else match.displayTime.ifBlank { "VS" },
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                TeamChip(name = match.awayTeam, badgeUrl = match.awayBadge, modifier = Modifier.weight(1f))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.venue.ifBlank { match.lastEvent },
                    color = LiquidPalette.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (reminderOn) LiquidPalette.GoldAccent else Color(0x24FFFFFF))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (reminderOn) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = if (reminderOn) Color(0xFF0F172A) else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (reminderOn) strings.remindOn else strings.remindOff,
                        color = if (reminderOn) Color(0xFF0F172A) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamChip(name: String, badgeUrl: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0x24FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            if (badgeUrl.isNotBlank()) {
                AsyncImage(
                    model = badgeUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Icon(Icons.Rounded.SportsSoccer, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = name,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
