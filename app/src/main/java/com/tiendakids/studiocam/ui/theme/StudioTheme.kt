package com.tiendakids.studiocam.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class StudioSemanticColors(
    val actionGreen: Color,
    val onActionGreen: Color,
    val canvasStage: Color,
    val hairlineBorder: Color,
    val skeletonBase: Color,
    val warningBanner: Color,
)

val LocalStudioColors = staticCompositionLocalOf {
    StudioSemanticColors(
        actionGreen = Color(0xFF1F7A44),
        onActionGreen = Color(0xFFFFFFFF),
        canvasStage = Color(0xFFEEE7DC),
        hairlineBorder = Color(0xFFE3D8CA),
        skeletonBase = Color(0xFFEAE1D5),
        warningBanner = Color(0xFFC2520B),
    )
}

private val LightSemanticColors = StudioSemanticColors(
    actionGreen = Color(0xFF1F7A44),
    onActionGreen = Color(0xFFFFFFFF),
    canvasStage = Color(0xFFEEE7DC),
    hairlineBorder = Color(0xFFE3D8CA),
    skeletonBase = Color(0xFFEAE1D5),
    warningBanner = Color(0xFFC2520B),
)

private val DarkSemanticColors = StudioSemanticColors(
    actionGreen = Color(0xFF2D9658),
    onActionGreen = Color(0xFFFFFFFF),
    canvasStage = Color(0xFF231F1C),
    hairlineBorder = Color(0xFF3E3731),
    skeletonBase = Color(0xFF322C28),
    warningBanner = Color(0xFFD96B27),
)

private val StudioLightColors = lightColorScheme(
    primary = Color(0xFF487678),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBE9),
    onPrimaryContainer = Color(0xFF173133),
    secondary = Color(0xFFC96B52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF5E2D4),
    onSecondaryContainer = Color(0xFF3A221A),
    background = Color(0xFFFBF8F3),
    onBackground = Color(0xFF26211D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF26211D),
    surfaceVariant = Color(0xFFF3ECE1),
    onSurfaceVariant = Color(0xFF5D534A),
    outline = Color(0xFF9A8E82),
    outlineVariant = Color(0xFFE3D8CA),
)

private val StudioDarkColors = darkColorScheme(
    primary = Color(0xFF8BC0C3),
    onPrimary = Color(0xFF0E2527),
    primaryContainer = Color(0xFF244345),
    onPrimaryContainer = Color(0xFFDCEBE9),
    secondary = Color(0xFFF09D84),
    onSecondary = Color(0xFF3B1A11),
    secondaryContainer = Color(0xFF54362A),
    onSecondaryContainer = Color(0xFFF7E5D6),
    background = Color(0xFF181513),
    onBackground = Color(0xFFF5EFE6),
    surface = Color(0xFF231F1C),
    onSurface = Color(0xFFF5EFE6),
    surfaceVariant = Color(0xFF2F2A26),
    onSurfaceVariant = Color(0xFFCBBFB2),
    outline = Color(0xFF8C8075),
    outlineVariant = Color(0xFF3E3731),
)

private val StudioTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun StudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalStudioColors provides semantic) {
        MaterialTheme(
            colorScheme = if (darkTheme) StudioDarkColors else StudioLightColors,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content,
        )
    }
}
