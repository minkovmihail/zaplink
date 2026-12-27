package com.zaplink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Purple40,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = Purple80,
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF1A1A40),
    secondary = PurpleGrey40,
    onSecondary = androidx.compose.ui.graphics.Color.White,
    secondaryContainer = PurpleGrey80,
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF1E1A2B),
    tertiary = Pink40,
    onTertiary = androidx.compose.ui.graphics.Color.White,
    tertiaryContainer = Pink80,
    onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF31111D),
    surface = SurfaceLight,
    onSurface = androidx.compose.ui.graphics.Color(0xFF1B1B1F),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE4E1EC),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF47464F),
)

private val DarkColors = darkColorScheme(
    primary = Purple80,
    onPrimary = androidx.compose.ui.graphics.Color(0xFF2A2A5A),
    primaryContainer = Purple40,
    onPrimaryContainer = Purple80,
    secondary = PurpleGrey80,
    onSecondary = androidx.compose.ui.graphics.Color(0xFF332D41),
    secondaryContainer = PurpleGrey40,
    onSecondaryContainer = PurpleGrey80,
    tertiary = Pink80,
    onTertiary = androidx.compose.ui.graphics.Color(0xFF492532),
    tertiaryContainer = Pink40,
    onTertiaryContainer = Pink80,
    surface = SurfaceDark,
    onSurface = androidx.compose.ui.graphics.Color(0xFFE4E1E9),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF47464F),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFC9C5D2),
)

/**
 * ZapLink application theme.
 *
 * Dynamic color is deliberately not used yet: M0 keeps a restrained,
 * predictable visual identity. It can be revisited in a later milestone.
 */
@Composable
fun ZapLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZapLinkTypography,
        content = content,
    )
}
