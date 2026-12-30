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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btvplayer.tv.BuildConfig
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.AppSettings
import com.btvplayer.tv.data.BufferPreset
import com.btvplayer.tv.data.CacheManager
import com.btvplayer.tv.data.HomeSection
import com.btvplayer.tv.data.VideoQuality
import com.btvplayer.tv.ui.theme.ThemeKey
import com.btvplayer.tv.data.UpdateInfo
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.IosToggleSwitch
import com.btvplayer.tv.ui.theme.LiquidPalette

@Composable
fun SettingsScreen(
    strings: AppStrings,
    settings: AppSettings,
    updateInfo: UpdateInfo?,
    updateChecking: Boolean,
    updateProgress: Int?,
    updateReadyToInstall: Boolean,
    updateStatusMsg: String?,
    onUpdateSettings: (AppSettings) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenUpdateInBrowser: () -> Unit,
    onOpenSetup: () -> Unit,
    onClearCache: () -> Unit,
    cacheSizeBytes: Long = 0L,
    onToggleLaunchOnBoot: () -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(strings.settingsTitle, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }

        // iOS 27 Software Update Online (OTA) Card
        item {
            GlassSurface(shape = RoundedCornerShape(30.dp), strong = true, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0x300EA5E9), Color(0x127C3AED))))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF2563EB)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            Column {
                                Text(strings.softwareUpdate, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                val sub = when {
                                    updateInfo != null -> "${strings.currentVersion}: v${BuildConfig.VERSION_NAME}  •  ${strings.updateAvailable}: ${updateInfo.versionName}"
                                    else -> "${strings.currentVersion}: v${BuildConfig.VERSION_NAME}  •  ${strings.upToDate}"
                                }
                                Text(sub, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (updateReadyToInstall) {
                                GlassPillButton(
                                    label = strings.installNow,
                                    accentColor = LiquidPalette.EmeraldLive,
                                    onClick = onInstallUpdate
                                )
                            } else if (updateInfo != null && updateProgress == null) {
                                GlassPillButton(
                                    label = strings.updateNow,
                                    primary = true,
                                    onClick = onDownloadUpdate
                                )
                            }
                            GlassPillButton(
                                label = if (updateChecking) "..." else strings.checkUpdates,
                                icon = Icons.Rounded.Refresh,
                                onClick = onCheckUpdates
                            )
                            // Always a working way to get the file, even if the in-app download fails.
                            if (updateInfo != null) {
                                GlassPillButton(
                                    label = strings.downloadInBrowser,
                                    icon = Icons.Rounded.OpenInNew,
                                    onClick = onOpenUpdateInBrowser
                                )
                            }
                        }
                    }

                    if (updateInfo != null) {
                        val notes = if (settings.language == AppLanguage.AR) updateInfo.changelogAr else updateInfo.changelogEn
                        if (notes.isNotBlank()) {
                            Text(
                                text = notes,
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x1EFFFFFF))
                                    .padding(12.dp)
                            )
                        }
                    }

                    if (updateProgress != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(strings.downloading, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("$updateProgress%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x28FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((updateProgress / 100f).coerceIn(0f, 1f))
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(Brush.horizontalGradient(listOf(LiquidPalette.AppleBlue, LiquidPalette.EmeraldLive)))
                                )
                            }
                        }
                    }

                    if (!updateStatusMsg.isNullOrBlank()) {
                        Text(updateStatusMsg, color = LiquidPalette.GoldAccent, fontSize = 11.sp)
                    }

                }
            }
        }

        // Home screen and playback controls, right at the top so they are easy to find
        item {
            Text(
                text = if (settings.language == AppLanguage.AR) "الشاشة الرئيسية" else "Home screen",
                color = LiquidPalette.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        item {
            GlassSurface(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column {
                    val order = if (settings.homeSectionOrder.isEmpty()) HomeSection.defaultOrder else settings.homeSectionOrder
                    order.forEachIndexed { index, section ->
                        if (index > 0) HorizontalDivider(color = Color(0x1CFFFFFF))
                        HomeSectionRow(
                            label = if (settings.language == AppLanguage.AR) section.labelAr else section.labelEn,
                            visible = !settings.hiddenHomeSections.contains(section),
                            canMoveUp = index > 0,
                            canMoveDown = index < order.size - 1,
                            onToggle = {
                                val hidden = settings.hiddenHomeSections
                                onUpdateSettings(
                                    settings.copy(
                                        hiddenHomeSections = if (hidden.contains(section)) hidden - section else hidden + section
                                    )
                                )
                            },
                            onMoveUp = { onUpdateSettings(settings.copy(homeSectionOrder = moveSection(order, index, -1))) },
                            onMoveDown = { onUpdateSettings(settings.copy(homeSectionOrder = moveSection(order, index, 1))) }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = if (settings.language == AppLanguage.AR) "التشغيل" else "Playback",
                color = LiquidPalette.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        item {
            GlassSurface(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (settings.language == AppLanguage.AR) "الجودة الافتراضية" else "Default quality",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VideoQuality.values().forEach { q ->
                            GlassPillButton(
                                label = if (settings.language == AppLanguage.AR) q.labelAr else q.labelEn,
                                primary = settings.videoQuality == q,
                                onClick = { onUpdateSettings(settings.copy(videoQuality = q)) }
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0x1CFFFFFF))
                    Text(
                        text = if (settings.language == AppLanguage.AR) "حجم البافر" else "Buffer size",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BufferPreset.values().forEach { preset ->
                            GlassPillButton(
                                label = if (settings.language == AppLanguage.AR) preset.labelAr else preset.labelEn,
                                primary = settings.bufferPreset == preset,
                                onClick = { onUpdateSettings(settings.copy(bufferPreset = preset)) }
                            )
                        }
                    }
                    Text(
                        text = if (settings.language == AppLanguage.AR) {
                            "البافر الأكبر يقلل التقطيع على النت الضعيف، والأصغر يبدأ أسرع."
                        } else {
                            "A bigger buffer smooths a weak connection, a smaller one starts faster."
                        },
                        color = LiquidPalette.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        item {
            Text(
                text = if (settings.language == AppLanguage.AR) "المظهر" else "Appearance",
                color = LiquidPalette.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        item {
            GlassSurface(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeKey.values().forEach { key ->
                            GlassPillButton(
                                label = if (settings.language == AppLanguage.AR) key.labelAr else key.labelEn,
                                primary = settings.theme == key,
                                onClick = { onUpdateSettings(settings.copy(theme = key)) }
                            )
                        }
                    }
                    Text(
                        text = if (settings.language == AppLanguage.AR) {
                            "الثيم بيغيّر الخلفية وكل الكروت والألوان في البرنامج كله."
                        } else {
                            "The theme restyles the backdrop, every card and the accent colours across the app."
                        },
                        color = LiquidPalette.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        item {
            Text(
                text = if (settings.language == AppLanguage.AR) "إشعارات الرياضة" else "Sports notifications",
                color = LiquidPalette.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        item {
            GlassSurface(shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                Column {
                    IosSettingToggleRow(
                        icon = Icons.Rounded.SportsSoccer,
                        iconBg = Color(0xFF22C55E),
                        label = if (settings.language == AppLanguage.AR) "بداية المباراة" else "Kick-off",
                        checked = settings.notifyKickoff,
                        onToggle = { onUpdateSettings(settings.copy(notifyKickoff = !settings.notifyKickoff)) }
                    )
                    HorizontalDivider(color = Color(0x1CFFFFFF))
                    IosSettingToggleRow(
                        icon = Icons.Rounded.SportsSoccer,
                        iconBg = Color(0xFF0EA5E9),
                        label = if (settings.language == AppLanguage.AR) "هدف" else "Goal",
                        checked = settings.notifyGoal,
                        onToggle = { onUpdateSettings(settings.copy(notifyGoal = !settings.notifyGoal)) }
                    )
                    HorizontalDivider(color = Color(0x1CFFFFFF))
                    IosSettingToggleRow(
                        icon = Icons.Rounded.SportsSoccer,
                        iconBg = Color(0xFFF59E0B),
                        label = if (settings.language == AppLanguage.AR) "ركلات الترجيح" else "Penalties",
                        checked = settings.notifyPenalty,
                        onToggle = { onUpdateSettings(settings.copy(notifyPenalty = !settings.notifyPenalty)) }
                    )
                    HorizontalDivider(color = Color(0x1CFFFFFF))
                    IosSettingToggleRow(
                        icon = Icons.Rounded.SportsSoccer,
                        iconBg = Color(0xFF8B5CF6),
                        label = if (settings.language == AppLanguage.AR) "نهاية المباراة" else "Full time",
                        checked = settings.notifyFullTime,
                        onToggle = { onUpdateSettings(settings.copy(notifyFullTime = !settings.notifyFullTime)) }
                    )
                }
            }
        }

        // Grouped iOS 27 Toggles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.groupSports, color = LiquidPalette.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                    GlassSurface(shape = RoundedCornerShape(26.dp)) {
                        Column {
                            IosSettingToggleRow(
                                icon = Icons.Rounded.SportsSoccer,
                                iconBg = Color(0xFF10B981),
                                label = strings.goalPopupLabel,
                                checked = settings.goalPopupEnabled,
                                onToggle = { onUpdateSettings(settings.copy(goalPopupEnabled = !settings.goalPopupEnabled)) }
                            )
                            HorizontalDivider(color = Color(0x1CFFFFFF))
                            IosSettingToggleRow(
                                icon = Icons.Rounded.NotificationsActive,
                                iconBg = Color(0xFFF59E0B),
                                label = strings.reminderSoundLabel,
                                checked = settings.reminderSoundEnabled,
                                onToggle = { onUpdateSettings(settings.copy(reminderSoundEnabled = !settings.reminderSoundEnabled)) }
                            )
                            HorizontalDivider(color = Color(0x1CFFFFFF))
                            IosSettingToggleRow(
                                icon = Icons.Rounded.DarkMode,
                                iconBg = Color(0xFF6366F1),
                                label = strings.autoNightMode,
                                checked = settings.autoNightMode,
                                onToggle = { onUpdateSettings(settings.copy(autoNightMode = !settings.autoNightMode)) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.groupPlayer, color = LiquidPalette.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                    GlassSurface(shape = RoundedCornerShape(26.dp)) {
                        Column {
                            IosSettingToggleRow(
                                icon = Icons.Rounded.HighQuality,
                                iconBg = Color(0xFF0EA5E9),
                                label = strings.hwDecodeLabel,
                                checked = settings.hwDecodingEnabled,
                                onToggle = { onUpdateSettings(settings.copy(hwDecodingEnabled = !settings.hwDecodingEnabled)) }
                            )
                            HorizontalDivider(color = Color(0x1CFFFFFF))
                            IosSettingToggleRow(
                                icon = Icons.Rounded.Refresh,
                                iconBg = Color(0xFF8B5CF6),
                                label = strings.autoReconnectLabel,
                                checked = settings.autoReconnectEnabled,
                                onToggle = { onUpdateSettings(settings.copy(autoReconnectEnabled = !settings.autoReconnectEnabled)) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.groupGeneral, color = LiquidPalette.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                    GlassSurface(shape = RoundedCornerShape(26.dp)) {
                        Column {
                            IosSettingToggleRow(
                                icon = Icons.Rounded.Radio,
                                iconBg = Color(0xFFEC4899),
                                label = strings.radioBgLabel,
                                checked = settings.radioBackgroundEnabled,
                                onToggle = { onUpdateSettings(settings.copy(radioBackgroundEnabled = !settings.radioBackgroundEnabled)) }
                            )
                            HorizontalDivider(color = Color(0x1CFFFFFF))
                            IosSettingToggleRow(
                                icon = Icons.Rounded.PowerSettingsNew,
                                iconBg = Color(0xFF22C55E),
                                label = if (settings.language == AppLanguage.AR) "فتح التطبيق مع تشغيل الجهاز" else "Open the app on device start",
                                checked = settings.launchOnBoot,
                                onToggle = onToggleLaunchOnBoot
                            )
                            HorizontalDivider(color = Color(0x1CFFFFFF))
                            IosSettingToggleRow(
                                icon = Icons.Rounded.SystemUpdate,
                                iconBg = Color(0xFF3B82F6),
                                label = strings.autoUpdateLabel,
                                checked = settings.autoCheckUpdates,
                                onToggle = { onUpdateSettings(settings.copy(autoCheckUpdates = !settings.autoCheckUpdates)) }
                            )
                            HorizontalDivider(color = Color(0x1CFFFFFF))
                            GlassFocusCard(
                                onClick = {
                                    val next = if (settings.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                                    onUpdateSettings(settings.copy(language = next))
                                },
                                shape = RoundedCornerShape(0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box(
                                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF6366F1)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Language, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        Text(strings.languageLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = if (settings.language == AppLanguage.AR) "العربية" else "English",
                                        color = LiquidPalette.AppleBlue,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.groupSubscription, color = LiquidPalette.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                    GlassSurface(shape = RoundedCornerShape(26.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassPillButton(
                                    label = strings.managePlaylists,
                                    primary = true,
                                    icon = Icons.Rounded.Add,
                                    onClick = onOpenSetup
                                )
                                GlassPillButton(
                                    label = strings.clearCache,
                                    icon = Icons.Rounded.DeleteSweep,
                                    onClick = onClearCache
                                )
                            }
                            Text(
                                text = (if (settings.language == AppLanguage.AR) "حجم الكاش" else "Cache size") +
                                    ": " + CacheManager.formatBytes(cacheSizeBytes),
                                color = LiquidPalette.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

    }
}

@Composable
private fun IosSettingToggleRow(
    icon: ImageVector,
    iconBg: Color,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    GlassFocusCard(
        onClick = onToggle,
        shape = RoundedCornerShape(0.dp),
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(10.dp))
            IosToggleSwitch(checked = checked)
        }
    }
}

private fun moveSection(order: List<HomeSection>, from: Int, delta: Int): List<HomeSection> {
    val to = from + delta
    if (from !in order.indices || to !in order.indices) return order
    val moved = order.toMutableList()
    val item = moved.removeAt(from)
    moved.add(to, item)
    return moved
}

@Composable
private fun HomeSectionRow(
    label: String,
    visible: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPillButton(
                label = "",
                icon = Icons.Rounded.KeyboardArrowUp,
                onClick = { if (canMoveUp) onMoveUp() }
            )
            GlassPillButton(
                label = "",
                icon = Icons.Rounded.KeyboardArrowDown,
                onClick = { if (canMoveDown) onMoveDown() }
            )
            GlassFocusCard(
                onClick = onToggle,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (visible) "ON" else "OFF",
                        color = if (visible) LiquidPalette.EmeraldLive else LiquidPalette.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
