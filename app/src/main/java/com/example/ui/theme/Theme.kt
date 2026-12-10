package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SeaShoreColorScheme = darkColorScheme(
    primary = LagoonTeal,
    onPrimary = AbyssNavy,
    primaryContainer = CoastalCard,
    onPrimaryContainer = SeafoamMint,
    secondary = SunlitGold,
    onSecondary = AbyssNavy,
    secondaryContainer = ColorTokens.WarmGoldSurface,
    onSecondaryContainer = SandIvory,
    tertiary = AmberSunset,
    onTertiary = AbyssNavy,
    background = AbyssNavy,
    onBackground = SandIvory,
    surface = DeepOcean,
    onSurface = SandIvory,
    surfaceVariant = LagoonSurface,
    onSurfaceVariant = MistBlue,
    outline = OutlineOcean,
    error = CoralRed,
    onError = AbyssNavy
)

private object ColorTokens {
    val WarmGoldSurface = androidx.compose.ui.graphics.Color(0xFF3E3014)
}

private val SeaShoreShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SeaShoreTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SeaShoreColorScheme,
        typography = SeaShoreTypography,
        shapes = SeaShoreShapes,
        content = content
    )
}
