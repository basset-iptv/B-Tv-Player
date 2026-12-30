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
                        language = language,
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
    language: AppLanguage,
    onToggleReminder: () -> Unit
) {
    // His reference layout: kickoff time and the reminder bell on the left, the two clubs stacked
    // with their badges, then a quiet footer strip carrying the competition and the date.
    val isArabic = language == AppLanguage.AR
    val kickoffText = when (match.status) {
        MatchStatus.LIVE -> match.minuteLabel.ifBlank { strings.liveBadge }
        MatchStatus.FINISHED -> "FT"
        MatchStatus.UPCOMING -> match.displayTime
    }
    val dateText = if (match.kickoffEpochMs > 0L) {
        java.text.SimpleDateFormat(
            if (isArabic) "EEE d MMM" else "EEE d MMM",
            if (isArabic) java.util.Locale("ar") else java.util.Locale.US
        ).format(java.util.Date(match.kickoffEpochMs))
    } else ""

    GlassFocusCard(
        onClick = onToggleReminder,
        shape = RoundedCornerShape(20.dp),
        highlighted = match.status == MatchStatus.LIVE || reminderOn,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.width(62.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = kickoffText,
                        color = if (match.status == MatchStatus.LIVE) LiquidPalette.EmeraldLive else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (reminderOn) LiquidPalette.GoldAccent else Color(0x22FFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (reminderOn) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                            contentDescription = if (reminderOn) strings.remindOn else strings.remindOff,
                            tint = if (reminderOn) Color(0xFF0F172A) else Color(0xCCFFFFFF),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .width(1.dp)
                        .height(54.dp)
                        .background(Color(0x22FFFFFF))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    MatchTeamRow(name = match.homeTeam, badge = match.homeBadge, score = match.homeScore)
                    MatchTeamRow(name = match.awayTeam, badge = match.awayBadge, score = match.awayScore)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x12FFFFFF))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.matchLeagueName(match).uppercase(if (isArabic) java.util.Locale("ar") else java.util.Locale.US),
                    color = LiquidPalette.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (match.status == MatchStatus.LIVE) "● ${strings.liveBadge}" else dateText,
                    color = if (match.status == MatchStatus.LIVE) LiquidPalette.EmeraldLive else LiquidPalette.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** One club in a match card: badge, name, and the goals it has scored once there are any. */
@Composable
private fun MatchTeamRow(name: String, badge: String, score: Int?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x1FFFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            if (badge.isNotBlank()) {
                AsyncImage(
                    model = badge,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = name.take(1).uppercase(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = name,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (score != null) {
            Text(
                text = score.toString(),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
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
