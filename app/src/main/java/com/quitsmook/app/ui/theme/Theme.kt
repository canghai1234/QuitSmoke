package com.quitsmook.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

data class QuitPalette(
    val heroTop: Color,
    val heroBottom: Color,
    val heroText: Color,
    val heroMuted: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val sage: Color,
    val onSage: Color,
    val gold: Color,
    val goldSoft: Color,
    val success: Color,
    val warning: Color,
    val outlineSoft: Color,
    val surfaceHigh: Color,
    val track: Color,
    val scrim: Color,
)

private val LightPalette = QuitPalette(
    heroTop = Color(0xFF103D50),
    heroBottom = Color(0xFF08625F),
    heroText = Color(0xFFFFF6EA),
    heroMuted = Color(0xFFB9D3C6),
    accent = Color(0xFFD76034),
    accentContainer = Color(0xFFFBE3D5),
    onAccentContainer = Color(0xFF6A2E18),
    sage = Color(0xFFE0F5EF),
    onSage = Color(0xFF00685E),
    gold = Color(0xFFB58A34),
    goldSoft = Color(0xFFF5E9CA),
    success = Color(0xFF2F7A63),
    warning = Color(0xFFC15A3B),
    outlineSoft = Color(0xFFDEE9E9),
    surfaceHigh = Color(0xFFFFFFFF),
    track = Color(0xFFDFE9EC),
    scrim = Color(0x660B2019),
)

val LocalQuitPalette = staticCompositionLocalOf { LightPalette }

private val LightColors = lightColorScheme(
    primary = Color(0xFF007D73),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0F5EF),
    onPrimaryContainer = Color(0xFF005E57),
    secondary = Color(0xFFCE6842),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFBE3D5),
    onSecondaryContainer = Color(0xFF6A2E18),
    tertiary = Color(0xFFA47A29),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF5E9CA),
    onTertiaryContainer = Color(0xFF4B380F),
    error = Color(0xFFB74739),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBE0DB),
    onErrorContainer = Color(0xFF6B1D17),
    background = Color(0xFFF3F7F7),
    onBackground = Color(0xFF113743),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF113743),
    surfaceVariant = Color(0xFFEDF3F4),
    onSurfaceVariant = Color(0xFF58737B),
    outline = Color(0xFFC7BDAE),
    outlineVariant = Color(0xFFDEE9ED),
    surfaceTint = Color(0xFF007D73),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF64E1C9),
    onPrimary = Color(0xFF0B3025),
    primaryContainer = Color(0xFF1C484A),
    onPrimaryContainer = Color(0xFFD9EDE0),
    secondary = Color(0xFFF1A37C),
    onSecondary = Color(0xFF43200E),
    secondaryContainer = Color(0xFF4A2C1F),
    onSecondaryContainer = Color(0xFFFFDBCA),
    tertiary = Color(0xFFE7C678),
    onTertiary = Color(0xFF3E2E0C),
    tertiaryContainer = Color(0xFF47391C),
    onTertiaryContainer = Color(0xFFFBE5B4),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5D1D18),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF10252D),
    onBackground = Color(0xFFF0EEE5),
    surface = Color(0xFF1C3640),
    onSurface = Color(0xFFF0EEE5),
    surfaceVariant = Color(0xFF28454E),
    onSurfaceVariant = Color(0xFFADC2C6),
    outline = Color(0xFF7B8D83),
    outlineVariant = Color(0xFF2C4750),
    surfaceTint = Color(0xFF64E1C9),
)

private val DarkPalette = QuitPalette(
    heroTop = Color(0xFF1D4B3E),
    heroBottom = Color(0xFF2B6755),
    heroText = Color(0xFFFFF5E8),
    heroMuted = Color(0xFFC0D8CB),
    accent = Color(0xFFF2A27A),
    accentContainer = Color(0xFF4A2C1F),
    onAccentContainer = Color(0xFFFFDBCA),
    sage = Color(0xFF1C484A),
    onSage = Color(0xFFCDE5D6),
    gold = Color(0xFFE7C678),
    goldSoft = Color(0xFF3F3218),
    success = Color(0xFF90CDB7),
    warning = Color(0xFFFFAB89),
    outlineSoft = Color(0xFF34463D),
    surfaceHigh = Color(0xFF1C3640),
    track = Color(0xFF2D3E36),
    scrim = Color(0xAA000000),
)

// V4: one quiet sans-serif family for both labels and the few large numbers.
// The old serif display made the dense screens feel like a magazine.
private val Display = FontFamily.SansSerif
private val Body = FontFamily.SansSerif

private val QuitTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 58.sp, lineHeight = 62.sp, letterSpacing = (-1.5).sp),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 50.sp, letterSpacing = (-1).sp),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 39.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 27.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.5.sp),
)

private val QuitShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(34.dp),
)

@Composable
fun QuitSmokeTheme(themeMode: String, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalQuitPalette provides if (dark) DarkPalette else LightPalette) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = QuitTypography,
            shapes = QuitShapes,
            content = content,
        )
    }
}

object QuitDimensions {
    val ScreenPadding = 22.dp
    val CardRadius = 28.dp
    val Gap = 14.dp
}
