package com.btvplayer.tv.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btvplayer.tv.data.AlertKind
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.DynamicAlert
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MainTab {
    HOME,
    LIVE,
    MOVIES,
    SERIES,
    SPORTS,
    RADIO,
    SETTINGS
}

@Composable
fun FloatingGlassNavBar(
    currentTab: MainTab,
    language: AppLanguage,
    strings: AppStrings,
    onSelectTab: (MainTab) -> Unit,
    onOpenData: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    var clock by remember { mutableStateOf(formatClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = formatClock()
            delay(60_000L)
        }
    }

    val tabs = listOf(
        Triple(MainTab.HOME, strings.tabHome, Icons.Rounded.Home),
        Triple(MainTab.LIVE, strings.tabLive, Icons.Rounded.LiveTv),
        Triple(MainTab.MOVIES, strings.tabMovies, Icons.Rounded.Movie),
        Triple(MainTab.SERIES, strings.tabSeries, Icons.Rounded.Tv),
        Triple(MainTab.SPORTS, strings.tabSports, Icons.Rounded.SportsSoccer),
        Triple(MainTab.RADIO, strings.tabRadio, Icons.Rounded.Radio),
        Triple(MainTab.SETTINGS, strings.tabSettings, Icons.Rounded.Settings)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand badge + live dot
        GlassSurface(shape = CircleShape, strong = true) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LiquidPalette.EmeraldLive)
                )
                Text(
                    text = "B Tv Player",
                    color = LiquidPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Floating iOS 27 capsule tab bar
        GlassSurface(shape = CircleShape, strong = true) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (tab, label, icon) ->
                    GlassNavTabPill(
                        label = label,
                        icon = icon,
                        selected = tab == currentTab,
                        onClick = { onSelectTab(tab) }
                    )
                }
            }
        }

        // Data / voice / weather + clock (language now lives in Settings)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassIconButton(
                icon = Icons.Rounded.DataUsage,
                contentDescription = if (language == AppLanguage.AR) "البيانات" else "Data",
                onClick = onOpenData
            )
            GlassIconButton(
                icon = Icons.Rounded.Mic,
                contentDescription = if (language == AppLanguage.AR) "بحث صوتي" else "Voice search",
                onClick = onOpenVoice
            )
            GlassIconButton(
                icon = Icons.Rounded.WbSunny,
                contentDescription = if (language == AppLanguage.AR) "الطقس" else "Weather",
                onClick = onOpenWeather
            )
            GlassSurface(shape = CircleShape) {
                Text(
                    text = clock,
                    color = LiquidPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun GlassNavTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val bg = when {
        selected -> Color.White
        focused -> Color(0xE6101A2B)
        else -> Color.Transparent
    }
    val fg = if (selected) Color(0xFF06121F) else Color.White

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .then(
                when {
                    focused && selected -> Modifier.border(2.dp, Color(0xFF06121F), CircleShape)
                    focused -> Modifier.border(1.5.dp, Color.White, CircleShape)
                    else -> Modifier
                }
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun GlassPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    accentColor: Color? = null,
    icon: ImageVector? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    // Contrast over bright video and in every theme: a light fill always carries near-black text,
    // and a dark fill always carries white. Nothing here relies on a translucent fill any more,
    // because a 25%-white pill with white text disappears on a bright picture.
    val bg = when {
        accentColor != null -> if (focused) accentColor else accentColor
        primary -> Color.White
        focused -> Color(0xE6101A2B)
        else -> Color(0x1EFFFFFF)
    }
    val fg = when {
        primary || accentColor != null -> Color(0xFF06121F)
        else -> Color.White
    }
    val borderColor = when {
        focused && (primary || accentColor != null) -> Color(0xFF06121F)
        focused -> Color.White
        primary || accentColor != null -> Color(0x33000000)
        else -> Color(0x38FFFFFF)
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(if (focused) 2.dp else 1.dp, borderColor, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun GlassTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isPassword: Boolean = false,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = LiquidPalette.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x38000000))
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = if (focused) Color.White else Color(0x2EFFFFFF),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(text = placeholder, color = LiquidPalette.TextMuted, fontSize = 13.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                interactionSource = interaction,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Floating iOS 27 Dynamic Island overlay for Live Goal alerts, 5-min match reminders, and OTA notices.
 */
@Composable
fun DynamicIslandOverlay(
    alert: DynamicAlert?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = alert != null,
        enter = slideInVertically { -it - 40 } + fadeIn(),
        exit = slideOutVertically { -it - 40 } + fadeOut(),
        modifier = modifier
    ) {
        if (alert != null) {
            val (badgeColor, icon) = when (alert.kind) {
                AlertKind.GOAL -> LiquidPalette.EmeraldLive to Icons.Rounded.SportsSoccer
                AlertKind.REMINDER -> LiquidPalette.GoldAccent to Icons.Rounded.NotificationsActive
                AlertKind.UPDATE -> LiquidPalette.AppleBlue to Icons.Rounded.SystemUpdate
                AlertKind.INFO -> Color.White to Icons.Rounded.LiveTv
            }
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clip(CircleShape)
                    .background(Color(0xD90E111D))
                    .border(1.2.dp, Color(0x4DFFFFFF), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.24f))
                        .border(1.dp, badgeColor.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(
                        text = alert.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (alert.subtitle.isNotBlank()) {
                        Text(
                            text = alert.subtitle,
                            color = LiquidPalette.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = alert.badge,
                        color = Color(0xFF0F172A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

fun generateQrBitmap(content: String, sizePx: Int = 360): ImageBitmap? = runCatching {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bmp.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
    bmp.asImageBitmap()
}.getOrNull()

private fun formatClock(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
