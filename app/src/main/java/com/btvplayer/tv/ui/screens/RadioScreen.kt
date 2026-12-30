package com.btvplayer.tv.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.RadioStation
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.GlassTextField
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette

@Composable
fun RadioScreen(
    strings: AppStrings,
    language: AppLanguage,
    stations: List<RadioStation>,
    activeUrl: String?,
    isPlaying: Boolean,
    sleepMinutes: Int,
    onPlayStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onRefreshDirectory: () -> Unit,
    onAddCustomStation: (String, String) -> Unit,
    onDeleteCustomStation: (String) -> Unit
) {
    var showAddForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    val currentIdx = stations.indexOfFirst { it.streamUrl == activeUrl }.coerceAtLeast(0)
    val currentStation = stations.getOrNull(currentIdx)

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
                Text(strings.radioTitle, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text(strings.radioSub, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(
                    label = strings.addStation,
                    icon = Icons.Rounded.Add,
                    onClick = { showAddForm = !showAddForm }
                )
                GlassPillButton(
                    label = strings.refreshEgyptianStations,
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefreshDirectory
                )
            }
        }

        if (showAddForm) {
            GlassSurface(shape = RoundedCornerShape(24.dp), strong = true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassTextField(
                        label = strings.stationName,
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = "Nogoum FM",
                        modifier = Modifier.weight(1f)
                    )
                    GlassTextField(
                        label = strings.streamUrl,
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        placeholder = "https://...",
                        modifier = Modifier.weight(1.4f)
                    )
                    GlassPillButton(
                        label = strings.save,
                        primary = true,
                        onClick = {
                            if (newName.isNotBlank() && newUrl.isNotBlank()) {
                                onAddCustomStation(newName.trim(), newUrl.trim())
                                newName = ""
                                newUrl = ""
                                showAddForm = false
                            }
                        }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Now Playing Liquid Glass Card (matches approved iOS 27 Radio mockup!)
            if (currentStation != null) {
                val accent = parseHexColor(currentStation.accentHex)
                GlassSurface(
                    shape = RoundedCornerShape(32.dp),
                    strong = true,
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent)))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Brush.linearGradient(listOf(accent, Color(0xFF1E1B4B))))
                                    .border(1.5.dp, Color(0x55FFFFFF), RoundedCornerShape(30.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Rounded.Radio, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                                    Text(currentStation.frequency, color = Color(0xDDFFFFFF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "● ${strings.liveBadge}",
                                color = LiquidPalette.DangerRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (language == AppLanguage.AR) currentStation.nameAr else currentStation.nameEn,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                            Text(
                                text = if (language == AppLanguage.AR) currentStation.descriptionAr else currentStation.descriptionEn,
                                color = LiquidPalette.TextSecondary,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }

                        // Subtle Equalizer Bars
                        EqualizerRow(active = isPlaying && activeUrl == currentStation.streamUrl)

                        // Controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            GlassFocusCard(
                                onClick = {
                                    val prev = stations[(currentIdx - 1 + stations.size) % stations.size]
                                    onPlayStation(prev)
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            GlassFocusCard(
                                onClick = {
                                    if (activeUrl == currentStation.streamUrl) onTogglePlayPause()
                                    else onPlayStation(currentStation)
                                },
                                shape = CircleShape,
                                highlighted = true,
                                modifier = Modifier.size(50.dp)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying && activeUrl == currentStation.streamUrl) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color(0xFF0F172A),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            GlassFocusCard(
                                onClick = {
                                    val next = stations[(currentIdx + 1) % stations.size]
                                    onPlayStation(next)
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }

                        GlassPillButton(
                            label = if (sleepMinutes > 0) strings.sleepTimerMin(sleepMinutes) else strings.sleepTimerOff,
                            icon = Icons.Rounded.Schedule,
                            onClick = onCycleSleepTimer
                        )
                    }
                }
            }

            // Station Tiles Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(stations, key = { it.id }) { st ->
                    val active = activeUrl == st.streamUrl
                    val accent = parseHexColor(st.accentHex)
                    GlassFocusCard(
                        onClick = { onPlayStation(st) },
                        shape = RoundedCornerShape(22.dp),
                        highlighted = active,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.45f))))
                                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Radio, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == AppLanguage.AR) st.nameAr else st.nameEn,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = st.frequency,
                                    color = LiquidPalette.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(LiquidPalette.EmeraldLive)
                                )
                            } else if (st.isCustom) {
                                GlassFocusCard(
                                    onClick = { onDeleteCustomStation(st.id) },
                                    shape = CircleShape,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = LiquidPalette.DangerRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqualizerRow(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "eq")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(26.dp)
    ) {
        val phases = listOf(450, 620, 390, 700, 520, 600, 480)
        phases.forEachIndexed { idx, dur ->
            val h by transition.animateFloat(
                initialValue = 6f,
                targetValue = if (active) (18f + (idx % 3) * 4f) else 6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(dur),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar$idx"
            )
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (active) h.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (active) 0.9f else 0.35f))
            )
        }
    }
}

private fun parseHexColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFFF97316))
