package com.dynamic.musicplayer.ui

import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dynamic.musicplayer.overlay.SettingsRepository

/**
 * One of the accent palettes shown in Settings. Every palette keeps the warm,
 * Echo-inspired canvas but swaps the accent family used by buttons, chips and
 * the immersive player.
 */
data class EchoPalette(
    val id: String,
    val label: String,
    val accent: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val blush: Color,
    val blushDeep: Color,
    val card: Color,
)

val EchoPalettes = listOf(
    EchoPalette(
        id = "coral",
        label = "Coral",
        accent = Color(0xFFE75B4A),
        accentDeep = Color(0xFFC94535),
        accentSoft = Color(0xFFF6DDD8),
        blush = Color(0xFFFBF3F1),
        blushDeep = Color(0xFFF3E5E2),
        card = Color(0xFFF9EAE7),
    ),
    EchoPalette(
        id = "sage",
        label = "Sage",
        accent = Color(0xFF4F8A6B),
        accentDeep = Color(0xFF3A6B52),
        accentSoft = Color(0xFFDDEDE4),
        blush = Color(0xFFF3F8F5),
        blushDeep = Color(0xFFE5F0EA),
        card = Color(0xFFEBF4EF),
    ),
    EchoPalette(
        id = "ocean",
        label = "Ocean",
        accent = Color(0xFF3E7BB6),
        accentDeep = Color(0xFF2D5F8F),
        accentSoft = Color(0xFFDCE9F6),
        blush = Color(0xFFF1F6FB),
        blushDeep = Color(0xFFE2ECF6),
        card = Color(0xFFE9F1F9),
    ),
    EchoPalette(
        id = "grape",
        label = "Grape",
        accent = Color(0xFF8659B5),
        accentDeep = Color(0xFF66428C),
        accentSoft = Color(0xFFEBE1F6),
        blush = Color(0xFFF7F2FB),
        blushDeep = Color(0xFFEDE5F5),
        card = Color(0xFFF2EBF9),
    ),
    EchoPalette(
        id = "amber",
        label = "Amber",
        accent = Color(0xFFC97A2B),
        accentDeep = Color(0xFFA15D1B),
        accentSoft = Color(0xFFF8E7D5),
        blush = Color(0xFFFCF6EF),
        blushDeep = Color(0xFFF5EBDF),
        card = Color(0xFFF9F0E5),
    ),
    EchoPalette(
        id = "rose",
        label = "Rose",
        accent = Color(0xFFC0567C),
        accentDeep = Color(0xFF98405F),
        accentSoft = Color(0xFFF5DFE8),
        blush = Color(0xFFFCF2F5),
        blushDeep = Color(0xFFF5E5EB),
        card = Color(0xFFF9EBF0),
    ),
)

fun echoPalette(id: String): EchoPalette =
    EchoPalettes.firstOrNull { it.id == id } ?: EchoPalettes.first()

val LocalEchoPalette = staticCompositionLocalOf { EchoPalettes.first() }
val LocalEchoDarkTheme = staticCompositionLocalOf { false }
val LocalEchoPureBlack = staticCompositionLocalOf { false }

/**
 * Static colours shared by the browsing chrome. Accent colours should come from
 * [LocalEchoPalette] or [MaterialTheme.colorScheme], not from this object.
 */
object EchoColors {
    val Ink = Color(0xFF1C1B1E)
    val InkMuted = Color(0xFF777276)
    val PlayerBlack = Color(0xFF09090B)
    val PlayerSurface = Color(0xFF17171B)
    val White = Color.White
}

private fun lightColors(palette: EchoPalette) = lightColorScheme(
    primary = palette.accent,
    onPrimary = Color.White,
    primaryContainer = palette.accentSoft,
    onPrimaryContainer = palette.accentDeep,
    secondary = EchoColors.Ink,
    onSecondary = Color.White,
    secondaryContainer = palette.blushDeep,
    onSecondaryContainer = EchoColors.Ink,
    background = palette.blush,
    onBackground = EchoColors.Ink,
    surface = palette.card,
    onSurface = EchoColors.Ink,
    surfaceVariant = palette.blushDeep,
    onSurfaceVariant = EchoColors.InkMuted,
    outline = Color(0xFFDDD4D1),
    outlineVariant = Color(0xFFEADFDC),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFFE2DE),
    onErrorContainer = Color(0xFF5C1813),
)

private fun darkColors(palette: EchoPalette, pureBlack: Boolean) = darkColorScheme(
    primary = palette.accent,
    onPrimary = Color.White,
    primaryContainer = lerp(palette.accentDeep, Color.Black, 0.55f),
    onPrimaryContainer = palette.accentSoft,
    secondary = Color(0xFFE9E1E4),
    onSecondary = Color(0xFF1A171B),
    secondaryContainer = palette.accentDeep,
    onSecondaryContainer = Color.White,
    background = if (pureBlack) Color.Black else Color(0xFF121013),
    onBackground = Color(0xFFF5EFF1),
    surface = if (pureBlack) Color.Black else Color(0xFF1B181C),
    onSurface = Color(0xFFF5EFF1),
    surfaceVariant = if (pureBlack) Color(0xFF141414) else Color(0xFF2A2429),
    onSurfaceVariant = Color(0xFFCBC2C7),
    outline = Color(0xFF938A8F),
    outlineVariant = if (pureBlack) Color(0xFF242424) else Color(0xFF3C353A),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF3B1512),
    onErrorContainer = Color(0xFFFFDAD6),
)

private fun playerColors(palette: EchoPalette, pureBlack: Boolean) = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2B2B31),
    onPrimaryContainer = Color.White,
    secondary = palette.accent,
    onSecondary = Color.White,
    secondaryContainer = palette.accentDeep,
    onSecondaryContainer = Color.White,
    background = if (pureBlack) Color.Black else EchoColors.PlayerBlack,
    onBackground = Color.White,
    surface = if (pureBlack) Color.Black else EchoColors.PlayerSurface,
    onSurface = Color.White,
    surfaceVariant = if (pureBlack) Color(0xFF101010) else Color(0xFF2A2A30),
    onSurfaceVariant = Color(0xFFB9B5BC),
    outline = Color(0xFF48464D),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF3B1512),
    onErrorContainer = Color(0xFFFFDAD6),
)

private fun ColorScheme.withPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF141414),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0C),
    surfaceContainer = Color(0xFF121214),
    surfaceContainerHigh = Color(0xFF19191C),
    surfaceContainerHighest = Color(0xFF202024),
)

private fun dynamicPalette(scheme: ColorScheme, dark: Boolean): EchoPalette = EchoPalette(
    id = "dynamic",
    label = "Wallpaper",
    accent = scheme.primary,
    accentDeep = if (dark) scheme.primaryContainer else scheme.onPrimaryContainer,
    accentSoft = scheme.primaryContainer,
    blush = scheme.background,
    blushDeep = scheme.surfaceVariant,
    card = scheme.surface,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicPlayerTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    var paletteId by remember { mutableStateOf(settings.themePalette) }
    var themeMode by remember { mutableStateOf(settings.themeMode) }
    var materialYou by remember { mutableStateOf(settings.materialYou) }
    var pureBlack by remember { mutableStateOf(settings.pureBlack) }

    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                SettingsRepository.KEY_THEME_PALETTE -> paletteId = settings.themePalette
                SettingsRepository.KEY_THEME_MODE -> themeMode = settings.themeMode
                SettingsRepository.KEY_MATERIAL_YOU -> materialYou = settings.materialYou
                SettingsRepository.KEY_PURE_BLACK -> pureBlack = settings.pureBlack
            }
        }
        settings.registerListener(listener)
        onDispose { settings.unregisterListener(listener) }
    }

    val darkTheme = when (themeMode) {
        SettingsRepository.THEME_DARK -> true
        SettingsRepository.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val dynamicAvailable = materialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val basePalette = echoPalette(paletteId)

    val colors = remember(darkTheme, dynamicAvailable, basePalette, pureBlack) {
        when {
            dynamicAvailable && darkTheme -> dynamicDarkColorScheme(context)
                .let { if (pureBlack) it.withPureBlack() else it }

            dynamicAvailable -> dynamicLightColorScheme(context)
            darkTheme -> darkColors(basePalette, pureBlack)
            else -> lightColors(basePalette)
        }
    }

    val palette = if (dynamicAvailable) {
        remember(colors, darkTheme) { dynamicPalette(colors, darkTheme) }
    } else {
        basePalette
    }

    CompositionLocalProvider(
        LocalEchoPalette provides palette,
        LocalEchoDarkTheme provides darkTheme,
        LocalEchoPureBlack provides pureBlack,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = EchoTypography,
            content = content,
        )
    }
}

/** Dark palette used by the immersive full-screen player. */
@Composable
fun EchoPlayerTheme(content: @Composable () -> Unit) {
    val palette = LocalEchoPalette.current
    val pureBlack = LocalEchoPureBlack.current
    val colors = remember(palette, pureBlack) { playerColors(palette, pureBlack) }
    MaterialTheme(
        colorScheme = colors,
        typography = EchoTypography,
        content = content,
    )
}
