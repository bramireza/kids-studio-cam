package com.tiendakids.studiocam.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StudioLightColors = lightColorScheme(
    primary = Color(0xFF6B9B9E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EAE8),
    onPrimaryContainer = Color(0xFF1F3537),
    secondary = Color(0xFFF16D58),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2DEC9),
    onSecondaryContainer = Color(0xFF3A281E),
    background = Color(0xFFFAF6EE),
    onBackground = Color(0xFF2B2623),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2B2623),
    surfaceVariant = Color(0xFFF3ECE0),
    onSurfaceVariant = Color(0xFF5A514A),
)

@Composable
fun StudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioLightColors,
        content = content,
    )
}
