package com.tiendakids.studiocam.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StudioLightColors = lightColorScheme(
    primary = Color(0xFF5D8E91),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EAE8),
    onPrimaryContainer = Color(0xFF1A3032),
    secondary = Color(0xFFE07A5F),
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

private val StudioDarkColors = darkColorScheme(
    primary = Color(0xFF8ABAC0),
    onPrimary = Color(0xFF102527),
    primaryContainer = Color(0xFF29474A),
    onPrimaryContainer = Color(0xFFD9EAE8),
    secondary = Color(0xFFF09D84),
    onSecondary = Color(0xFF3B1A11),
    secondaryContainer = Color(0xFF54362A),
    onSecondaryContainer = Color(0xFFF7E5D6),
    background = Color(0xFF1D1A18),
    onBackground = Color(0xFFF5EFE6),
    surface = Color(0xFF26221F),
    onSurface = Color(0xFFF5EFE6),
    surfaceVariant = Color(0xFF332E2A),
    onSurfaceVariant = Color(0xFFD2C7BC),
)

@Composable
fun StudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) StudioDarkColors else StudioLightColors,
        content = content,
    )
}
