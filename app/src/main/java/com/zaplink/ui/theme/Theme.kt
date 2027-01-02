package com.zaplink.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = SeedTealLight,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = Color(0xFFBCE8E1),
    onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF4A6360),
    onSecondary = androidx.compose.ui.graphics.Color.White,
    secondaryContainer = Color(0xFFD0E8E3),
    onSecondaryContainer = Color(0xFF0D1F1D),
    tertiary = Color(0xFF3F5A6B),
    onTertiary = androidx.compose.ui.graphics.Color.White,
    tertiaryContainer = Color(0xFFD1E5F2),
    onTertiaryContainer = Color(0xFF0A1F2B),
    surface = Color(0xFFF7FAF9),
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xFFDBE5E2),
    onSurfaceVariant = Color(0xFF3F4A47),
    outline = Color(0xFF6F7D7A),
)

private val DarkColorScheme = darkColorScheme(
    primary = SeedTealDark,
    onPrimary = Color(0xFF003735),
    primaryContainer = Color(0xFF00504A),
    onPrimaryContainer = Color(0xFFBCE8E1),
    secondary = Color(0xFFB9CCC8),
    onSecondary = Color(0xFF1E332F),
    secondaryContainer = Color(0xFF354E4A),
    onSecondaryContainer = Color(0xFFD0E8E3),
    tertiary = Color(0xFFAFC6D9),
    onTertiary = Color(0xFF233A49),
    tertiaryContainer = Color(0xFF354A5A),
    onTertiaryContainer = Color(0xFFD1E5F2),
    surface = Color(0xFF0F1514),
    onSurface = Color(0xFFE0E6E4),
    surfaceVariant = Color(0xFF3A4946),
    onSurfaceVariant = Color(0xFFBFC9C6),
    outline = Color(0xFF8A978F),
)

@Composable
fun ZapLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZapLinkTypography,
        shapes = ZapLinkShapes,
        content = content,
    )
}
