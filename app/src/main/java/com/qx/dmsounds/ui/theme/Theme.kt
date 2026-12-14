package com.qx.dmsounds.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "After hours" palette: near-black ink, violet → pink → amber accent. */
object Brand {
    val Bg = Color(0xFF0B0A12)
    val Surface = Color(0xFF15131F)
    val SurfaceHigh = Color(0xFF1E1B2B)
    val SurfaceHigher = Color(0xFF272338)
    val Outline = Color(0xFF2C2840)
    val Text = Color(0xFFF4F1FA)
    val TextMuted = Color(0xFFA39DB5)
    val TextFaint = Color(0xFF6E6883)

    val Violet = Color(0xFF8B5CF6)
    /** Violet for text and icons on dark surfaces (better contrast than [Violet]). */
    val VioletLight = Color(0xFFB39DFF)
    val Pink = Color(0xFFEC4899)
    val Amber = Color(0xFFF59E0B)
    val Green = Color(0xFF34D399)
    val Yellow = Color(0xFFFBBF24)
    val Red = Color(0xFFF87171)

    val Gradient = Brush.linearGradient(listOf(Violet, Pink, Amber))
    val GradientSoft = Brush.linearGradient(listOf(Violet.copy(alpha = .22f), Pink.copy(alpha = .16f), Amber.copy(alpha = .10f)))

    /** Avatar gradients, picked per name so each person keeps a recognisable colour. */
    val AvatarGradients = listOf(
        listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)),
        listOf(Color(0xFF06B6D4), Color(0xFF8B5CF6)),
        listOf(Color(0xFFF59E0B), Color(0xFFEF4444)),
        listOf(Color(0xFF10B981), Color(0xFF06B6D4)),
        listOf(Color(0xFFEC4899), Color(0xFFF59E0B)),
        listOf(Color(0xFF6366F1), Color(0xFF22D3EE)),
    )
}

private val colors = darkColorScheme(
    primary = Brand.Pink,
    onPrimary = Color.White,
    primaryContainer = Brand.Violet.copy(alpha = .25f),
    onPrimaryContainer = Brand.Text,
    secondary = Brand.Violet,
    tertiary = Brand.Amber,
    background = Brand.Bg,
    onBackground = Brand.Text,
    surface = Brand.Surface,
    onSurface = Brand.Text,
    surfaceVariant = Brand.SurfaceHigh,
    onSurfaceVariant = Brand.TextMuted,
    surfaceContainer = Brand.Surface,
    surfaceContainerHigh = Brand.SurfaceHigh,
    surfaceContainerHighest = Brand.SurfaceHigher,
    outline = Brand.Outline,
    outlineVariant = Brand.Outline,
    error = Brand.Red,
)

private val base = Typography()
private val typography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
)

private val shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun DmSoundsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
        // Screens draw on our own background rather than a Material Surface, so set the default
        // text/icon colour explicitly; otherwise plain Text falls back to black.
        CompositionLocalProvider(LocalContentColor provides Brand.Text, content = content)
    }
}
