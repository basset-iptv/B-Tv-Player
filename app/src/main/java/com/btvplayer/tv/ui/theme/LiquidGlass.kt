package com.btvplayer.tv.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object LiquidPalette {
    val DeepNight = Color(0xFF0B0D17)
    val Twilight = Color(0xFF141626)
    val VioletGlow = Color(0xFF7C3AED)
    val SkyGlow = Color(0xFF0EA5E9)
    val AmberGlow = Color(0xFFF97316)
    val RoseGlow = Color(0xFFBE185D)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xB8F8FAFC)
    val TextMuted = Color(0x80F8FAFC)

    val EmeraldLive = Color(0xFF34D399)
    val GoldAccent = Color(0xFFFBBF24)
    val DangerRed = Color(0xFFFB7185)
    val AppleGreen = Color(0xFF34C759)
    val AppleBlue = Color(0xFF38BDF8)

    val GlassBase = Color(0x18FFFFFF)
    val GlassStrong = Color(0x28FFFFFF)
    val GlassFocused = Color(0x30FFFFFF)
    val GlassDark = Color(0xB80E111D)
    val GlassRim = Color(0x38FFFFFF)
    val GlassRimFocused = Color(0xD9FFFFFF)
}

private val BTvColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color(0xFF0F172A),
    secondary = LiquidPalette.AppleBlue,
    background = LiquidPalette.DeepNight,
    surface = LiquidPalette.Twilight,
    onBackground = LiquidPalette.TextPrimary,
    onSurface = LiquidPalette.TextPrimary
)

@Composable
fun BTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BTvColorScheme,
        content = content
    )
}

/**
 * Rich iOS 27 atmospheric twilight backdrop tuned for 60fps on Xiaomi TV Box (no costly full-screen blur passes).
 */
@Composable
fun LiquidGlassBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0B0D17), Color(0xFF141628), Color(0xFF0E101C)),
                    start = Offset.Zero,
                    end = Offset(1920f, 1080f)
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(LiquidPalette.VioletGlow.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(280f, 180f),
                    radius = 780f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(LiquidPalette.AmberGlow.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(1680f, 180f),
                    radius = 700f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(LiquidPalette.SkyGlow.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(1460f, 920f),
                    radius = 760f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(LiquidPalette.RoseGlow.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(340f, 960f),
                    radius = 680f
                )
            ),
        content = content
    )
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val bgTop = if (strong) Color(0x2BFFFFFF) else Color(0x1EFFFFFF)
    val bgBot = if (strong) Color(0x14FFFFFF) else Color(0x0DFFFFFF)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color(0x55FFFFFF), Color(0x18FFFFFF), Color(0x2DFFFFFF))
                ),
                shape = shape
            ),
        content = content
    )
}

/**
 * TV D-pad focusable Liquid Glass card with luminous specular rim & subtle scale pop.
 */
@Composable
fun GlassFocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    highlighted: Boolean = false,
    content: @Composable BoxScope.(Boolean) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.035f else 1f,
        animationSpec = tween(160),
        label = "focusScale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> LiquidPalette.GlassRimFocused
            highlighted -> Color(0x88FFFFFF)
            else -> Color(0x28FFFFFF)
        },
        animationSpec = tween(160),
        label = "focusBorder"
    )
    val bgTop = when {
        focused -> Color(0x36FFFFFF)
        highlighted -> Color(0x2AFFFFFF)
        else -> Color(0x1BFFFFFF)
    }
    val bgBot = when {
        focused -> Color(0x1EFFFFFF)
        else -> Color(0x0CFFFFFF)
    }
    val borderWidth: Dp = if (focused) 2.dp else 1.dp

    Box(
        modifier = modifier
            .scale(scale)
            .then(
                if (focused) Modifier.shadow(14.dp, shape, ambientColor = Color(0x66FFFFFF), spotColor = Color(0x66FFFFFF))
                else Modifier
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(borderWidth, borderColor, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction),
        content = { content(focused) }
    )
}

/**
 * Classic iOS 27 rounded toggle switch designed for TV remote OK click.
 */
@Composable
fun IosToggleSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) LiquidPalette.AppleGreen else Color(0x38FFFFFF),
        animationSpec = tween(180),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(180),
        label = "switchThumb"
    )
    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, Color(0x33FFFFFF), CircleShape)
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
