package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AuraPulseDarkScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = TextPrimary,
    primaryContainer = GlassElevated,
    onPrimaryContainer = TextPrimary,
    secondary = HyperCyan,
    onSecondary = OledBlack,
    secondaryContainer = GlassSurface,
    onSecondaryContainer = HyperCyan,
    tertiary = PulseMagenta,
    onTertiary = TextPrimary,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = ColorTokens.SubtleDivider,
    error = PulseMagenta,
    onError = TextPrimary
)

private object ColorTokens {
    val SubtleDivider = androidx.compose.ui.graphics.Color(0x14FFFFFF)
}

val AuraPulseShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun AuraPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuraPulseDarkScheme,
        typography = AuraPulseTypography,
        shapes = AuraPulseShapes,
        content = content
    )
}
