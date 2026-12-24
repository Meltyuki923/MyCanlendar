package com.meltyuki.mycanlendar.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightFallbackColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFE8),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4D635F),
    surface = Color(0xFFF7FAF8),
    background = Color(0xFFF7FAF8),
)

private val DarkFallbackColors = darkColorScheme(
    primary = Color(0xFF83D5C9),
    onPrimary = Color(0xFF003732),
    primaryContainer = Color(0xFF005049),
    onPrimaryContainer = Color(0xFFA0F2E5),
    secondary = Color(0xFFB4CCC7),
    surface = Color(0xFF0E1513),
    background = Color(0xFF0E1513),
)

@Composable
fun MyCanlendarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkFallbackColors
        else -> LightFallbackColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
