package com.btvplayer.tv.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

/**
 * The app-wide look. Each theme restyles the backdrop, every glass surface, the focus rim and the
 * accent colours, so switching it changes the whole app and not just one screen.
 */
enum class ThemeKey(val labelAr: String, val labelEn: String) {
    IOS("آي أو إس", "iOS"),
    WINDOWS11("ويندوز ١١", "Windows 11"),
    UBUNTU("أوبونتو", "Ubuntu"),
    APPLETV("أبل تي في", "Apple TV"),
    CINEMA("سينمائي أسود", "Cinematic black");

    companion object {
        val default: ThemeKey = IOS
    }
}

/** Every colour a theme owns. Surfaces are what the cards are drawn with, rim is their border. */
data class ThemeColors(
    val backdropTop: Color,
    val backdropBottom: Color,
    val surface: Color,
    val surfaceStrong: Color,
    val surfaceFocused: Color,
    val surfaceHighlighted: Color,
    val rim: Color,
    val rimFocused: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentAlt: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
)

fun themeColors(key: ThemeKey): ThemeColors = when (key) {
    ThemeKey.IOS -> ThemeColors(
        backdropTop = Color(0xFF0B0D17),
        backdropBottom = Color(0xFF141626),
        surface = Color(0xFF161A28),
        surfaceStrong = Color(0xFF1C2030),
        surfaceFocused = Color(0xFF262C42),
        surfaceHighlighted = Color(0xFF20263A),
        rim = Color(0x33FFFFFF),
        rimFocused = Color(0xD9FFFFFF),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xB8F8FAFC),
        textMuted = Color(0x80F8FAFC),
        accent = Color(0xFF38BDF8),
        accentAlt = Color(0xFF7C3AED),
        success = Color(0xFF34D399),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFFB7185)
    )
    ThemeKey.WINDOWS11 -> ThemeColors(
        backdropTop = Color(0xFF0A0C10),
        backdropBottom = Color(0xFF12161C),
        surface = Color(0xFF1B1F27),
        surfaceStrong = Color(0xFF232833),
        surfaceFocused = Color(0xFF2C3341),
        surfaceHighlighted = Color(0xFF252B36),
        rim = Color(0x2EFFFFFF),
        rimFocused = Color(0xFFE6F2FF),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xC7FFFFFF),
        textMuted = Color(0x8AFFFFFF),
        accent = Color(0xFF60CDFF),
        accentAlt = Color(0xFF7A5AF8),
        success = Color(0xFF6CCB5F),
        warning = Color(0xFFFFC83D),
        danger = Color(0xFFFF99A4)
    )
    ThemeKey.UBUNTU -> ThemeColors(
        backdropTop = Color(0xFF2C001E),
        backdropBottom = Color(0xFF1A0012),
        surface = Color(0xFF3D0A2C),
        surfaceStrong = Color(0xFF4A0F35),
        surfaceFocused = Color(0xFF5C1442),
        surfaceHighlighted = Color(0xFF47102F),
        rim = Color(0x33FFB3C8),
        rimFocused = Color(0xFFE95420),
        textPrimary = Color(0xFFF7F2F5),
        textSecondary = Color(0xC7F7F2F5),
        textMuted = Color(0x8AF7F2F5),
        accent = Color(0xFFE95420),
        accentAlt = Color(0xFF77216F),
        success = Color(0xFF0E8420),
        warning = Color(0xFFF99B11),
        danger = Color(0xFFC7162B)
    )
    ThemeKey.APPLETV -> ThemeColors(
        backdropTop = Color(0xFF000000),
        backdropBottom = Color(0xFF0A0A0A),
        surface = Color(0xFF141414),
        surfaceStrong = Color(0xFF1C1C1E),
        surfaceFocused = Color(0xFF2C2C2E),
        surfaceHighlighted = Color(0xFF232325),
        rim = Color(0x2EFFFFFF),
        rimFocused = Color(0xFFFFFFFF),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xCCFFFFFF),
        textMuted = Color(0x8AFFFFFF),
        accent = Color(0xFF0A84FF),
        accentAlt = Color(0xFF5E5CE6),
        success = Color(0xFF30D158),
        warning = Color(0xFFFFD60A),
        danger = Color(0xFFFF453A)
    )
    ThemeKey.CINEMA -> ThemeColors(
        backdropTop = Color(0xFF000000),
        backdropBottom = Color(0xFF000000),
        surface = Color(0xFF0A0A0A),
        surfaceStrong = Color(0xFF101010),
        surfaceFocused = Color(0xFF1A1A1A),
        surfaceHighlighted = Color(0xFF141414),
        rim = Color(0x26FFFFFF),
        rimFocused = Color(0xFFFFFFFF),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xC2FFFFFF),
        textMuted = Color(0x7AFFFFFF),
        accent = Color(0xFFE5E5E5),
        accentAlt = Color(0xFF9A9A9A),
        success = Color(0xFF4ADE80),
        warning = Color(0xFFFDE68A),
        danger = Color(0xFFF87171)
    )
}

val LocalThemeColors = compositionLocalOf { themeColors(ThemeKey.default) }
val LocalThemeKey = compositionLocalOf { ThemeKey.default }

/** Holds the picked theme so the whole app recomposes when it changes. */
object ThemeState {
    val current = mutableStateOf(ThemeKey.default)
}
