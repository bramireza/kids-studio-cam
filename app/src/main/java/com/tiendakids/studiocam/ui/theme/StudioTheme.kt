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
    val actionPrimary: Color,
    val onActionPrimary: Color,
    val whatsappGreen: Color,
    val onWhatsappGreen: Color,
    val accentCoral: Color,
    val dockBackground: Color,
    val dockActivePill: Color,
    val dockActiveContent: Color,
    val dockInactiveContent: Color,
    val canvasStage: Color,
    val softInputFill: Color,
    val hairlineBorder: Color,
    val skeletonBase: Color,
)

private val LightSemanticColors = StudioSemanticColors(
    actionPrimary = Color(0xFF14151D),
    onActionPrimary = Color(0xFFFFFFFF),
    whatsappGreen = Color(0xFF169C4B),
    onWhatsappGreen = Color(0xFFFFFFFF),
    accentCoral = Color(0xFFFF4D6D),
    dockBackground = Color(0xFF14151D),
    dockActivePill = Color(0xFFFFFFFF),
    dockActiveContent = Color(0xFF14151D),
    dockInactiveContent = Color(0xFFB4B7C5),
    canvasStage = Color(0xFFEDEEF3),
    softInputFill = Color(0xFFF2F3F7),
    hairlineBorder = Color(0xFFE6E8F0),
    skeletonBase = Color(0xFFEAEBF1),
)

private val DarkSemanticColors = StudioSemanticColors(
    actionPrimary = Color(0xFFFFFFFF),
    onActionPrimary = Color(0xFF111218),
    whatsappGreen = Color(0xFF22B85E),
    onWhatsappGreen = Color(0xFFFFFFFF),
    accentCoral = Color(0xFFFF6B86),
    dockBackground = Color(0xFF22242F),
    dockActivePill = Color(0xFFFFFFFF),
    dockActiveContent = Color(0xFF111218),
    dockInactiveContent = Color(0xFF9EA2B3),
    canvasStage = Color(0xFF181A22),
    softInputFill = Color(0xFF222530),
    hairlineBorder = Color(0xFF2C2F3D),
    skeletonBase = Color(0xFF252834),
)

val LocalStudioColors = staticCompositionLocalOf { LightSemanticColors }

private val StudioLightColors = lightColorScheme(
    primary = Color(0xFF14151D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDEAFF),
    onPrimaryContainer = Color(0xFF2A1D6B),
    secondary = Color(0xFFFF4D6D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE5EB),
    onSecondaryContainer = Color(0xFF5C0D20),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF12131A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12131A),
    surfaceVariant = Color(0xFFF0F1F6),
    onSurfaceVariant = Color(0xFF5B6070),
    outline = Color(0xFF8B90A3),
    outlineVariant = Color(0xFFE4E6F0),
)

private val StudioDarkColors = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF111218),
    primaryContainer = Color(0xFF2F2859),
    onPrimaryContainer = Color(0xFFE9E4FF),
    secondary = Color(0xFFFF6B86),
    onSecondary = Color(0xFF3E0815),
    secondaryContainer = Color(0xFF5A1D2C),
    onSecondaryContainer = Color(0xFFFFD9E1),
    background = Color(0xFF0D0E13),
    onBackground = Color(0xFFF5F6FA),
    surface = Color(0xFF171921),
    onSurface = Color(0xFFF5F6FA),
    surfaceVariant = Color(0xFF222531),
    onSurfaceVariant = Color(0xFFB3B7C7),
    outline = Color(0xFF7B8094),
    outlineVariant = Color(0xFF2B2E3C),
)

private val StudioTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.6).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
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
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
