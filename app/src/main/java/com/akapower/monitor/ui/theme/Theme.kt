package com.akapower.monitor.ui.theme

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

val AkaLightColors = lightColorScheme(
    primary = Color(0xFF0B6B57),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA2F2D9),
    onPrimaryContainer = Color(0xFF002019),
    secondary = Color(0xFF4B635B),
    tertiary = Color(0xFF3F6375),
    background = Color(0xFFF7FAF8),
    surface = Color(0xFFF7FAF8),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurface = Color(0xFF191C1B),
    onSurfaceVariant = Color(0xFF3F4945),
    error = Color(0xFFBA1A1A),
)

val AkaDarkColors = darkColorScheme(
    primary = Color(0xFF86D6BD),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF005141),
    onPrimaryContainer = Color(0xFFA2F2D9),
    secondary = Color(0xFFB2CCC2),
    tertiary = Color(0xFFA7CCE1),
    background = Color(0xFF111413),
    surface = Color(0xFF111413),
    surfaceVariant = Color(0xFF3F4945),
    onSurface = Color(0xFFE0E4E1),
    onSurfaceVariant = Color(0xFFBFC9C3),
    error = Color(0xFFFFB4AB),
)

/** Material You colours on Android 12+ (detected at runtime), fixed brand colours below. */
@Composable
fun AkaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> AkaDarkColors
        else -> AkaLightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
