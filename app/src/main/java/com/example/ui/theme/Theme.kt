package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = MoroccanNavy,
    onPrimary = Color.White,
    primaryContainer = MoroccanNavyContainer,
    onPrimaryContainer = MoroccanNavyDeep,
    secondary = BrassGold,
    onSecondary = Color.White,
    secondaryContainer = BrassGoldContainer,
    onSecondaryContainer = Color(0xFF5A3D12),
    tertiary = AtlasEmerald,
    onTertiary = Color.White,
    tertiaryContainer = AtlasEmeraldContainer,
    onTertiaryContainer = Color(0xFF0E3D33),
    background = SurfaceIvory,
    onBackground = InkPrimary,
    surface = SurfacePure,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceCardAlt,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
    outlineVariant = Color(0xFFE7ECF2),
    error = StatusUnpaidFg,
    onError = Color.White,
    errorContainer = StatusUnpaidBg,
    onErrorContainer = StatusUnpaidFg
)

private val DarkColors = darkColorScheme(
    primary = BrassGoldLight,
    onPrimary = MoroccanNavyDeep,
    primaryContainer = MoroccanNavySoft,
    onPrimaryContainer = Color.White,
    secondary = BrassGoldLight,
    onSecondary = MoroccanNavyDeep,
    secondaryContainer = Color(0xFF3D2E15),
    onSecondaryContainer = BrassGoldContainer,
    tertiary = Color(0xFF52B69A),
    onTertiary = Color(0xFF072B22),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF22334D),
    error = Color(0xFFF28B82),
    onError = Color(0xFF490D09)
)

val FaturaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FaturaTheme(
    darkTheme: Boolean = false, // Clean white commercial invoice aesthetic by default
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = FaturaTypography,
        shapes = FaturaShapes,
        content = content
    )
}
