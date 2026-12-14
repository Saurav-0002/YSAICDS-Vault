package edu.shoolini.ysaicds.vault.ui.theme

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
    primary = VaultTealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0FAF5),
    onPrimaryContainer = VaultTealTextOnLight,
    secondary = VaultNavy,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightTextSecondary,
    tertiary = VaultAccentBlue,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextMuted,
    outline = LightBorderStrong,
    outlineVariant = LightBorder,
    error = StatusDangerLight,
    onError = Color.White,
    errorContainer = StatusDangerBgLight,
    onErrorContainer = StatusDangerLight
)

private val DarkColors = darkColorScheme(
    primary = VaultTealPrimary,
    onPrimary = VaultNavy,
    primaryContainer = Color(0xFF123B36),
    onPrimaryContainer = VaultTealPrimary,
    secondary = VaultNavySurface,
    onSecondary = DarkTextPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextSecondary,
    tertiary = Color(0xFF60A5FA),
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = StatusDangerDark,
    onError = DarkBackground,
    errorContainer = StatusDangerBgDark,
    onErrorContainer = StatusDangerDark
)

val YsaicdsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun YsaicdsVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = YsaicdsTypography,
        shapes = YsaicdsShapes,
        content = content
    )
}
