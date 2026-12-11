package com.dynamic.musicplayer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Colours lifted from the Echo Music browsing screens: a warm blush canvas,
 * pale rose cards and a coral accent. The full player keeps the same coral but
 * paints it over a near-black, artwork-driven backdrop.
 */
object EchoColors {
    val Coral = Color(0xFFE75B4A)
    val CoralDeep = Color(0xFFC94535)
    val CoralSoft = Color(0xFFF6DDD8)
    val Blush = Color(0xFFFBF3F1)
    val BlushDeep = Color(0xFFF3E5E2)
    val Card = Color(0xFFF9EAE7)
    val Ink = Color(0xFF1C1B1E)
    val InkMuted = Color(0xFF777276)
    val InkFaint = Color(0xFFA7A1A4)
    val PlayerBlack = Color(0xFF09090B)
    val PlayerSurface = Color(0xFF17171B)
    val White = Color.White
}

private val LightColors = lightColorScheme(
    primary = EchoColors.Coral,
    onPrimary = Color.White,
    primaryContainer = EchoColors.CoralSoft,
    onPrimaryContainer = EchoColors.CoralDeep,
    secondary = EchoColors.Ink,
    onSecondary = Color.White,
    secondaryContainer = EchoColors.BlushDeep,
    onSecondaryContainer = EchoColors.Ink,
    background = EchoColors.Blush,
    onBackground = EchoColors.Ink,
    surface = EchoColors.Card,
    onSurface = EchoColors.Ink,
    surfaceVariant = EchoColors.BlushDeep,
    onSurfaceVariant = EchoColors.InkMuted,
    outline = Color(0xFFDDD4D1),
    outlineVariant = Color(0xFFEADFDC),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFFE2DE),
    onErrorContainer = Color(0xFF5C1813),
)

private val PlayerColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2B2B31),
    onPrimaryContainer = Color.White,
    secondary = EchoColors.Coral,
    onSecondary = Color.White,
    background = EchoColors.PlayerBlack,
    onBackground = Color.White,
    surface = EchoColors.PlayerSurface,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2A2A30),
    onSurfaceVariant = Color(0xFFB9B5BC),
    outline = Color(0xFF48464D),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF3B1512),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val EchoTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-1.1).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun DynamicPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = EchoTypography,
        content = content,
    )
}

/** Dark palette used by the immersive full-screen player. */
@Composable
fun EchoPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PlayerColors,
        typography = EchoTypography,
        content = content,
    )
}
