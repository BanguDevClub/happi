package com.cassiofernando.happi.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LightColors = lightColorScheme(
    primary = Color(0xFFBB001B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6182A),
    onPrimaryContainer = Color(0xFFFFFBFF),
    inversePrimary = Color(0xFFFFB3AD),
    secondary = Color(0xFFAD3130),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFE6C66),
    onSecondaryContainer = Color(0xFF6D000B),
    tertiary = Color(0xFF006483),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF007EA4),
    onTertiaryContainer = Color(0xFFFBFDFF),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF291715),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF291715),
    surfaceVariant = Color(0xFFFFDAD7),
    onSurfaceVariant = Color(0xFF5D3F3D),
    surfaceTint = Color(0xFFBB001B),
    inverseSurface = Color(0xFF402B29),
    inverseOnSurface = Color(0xFFFFEDEB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF926E6B),
    outlineVariant = Color(0xFFE7BCB9),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFF8F7),
    surfaceContainer = Color(0xFFFFE9E7),
    surfaceContainerHigh = Color(0xFFFFE2DF),
    surfaceContainerHighest = Color(0xFFFDDBD7),
    surfaceContainerLow = Color(0xFFFFF0EF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFF4D2CF),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB3AD),
    onPrimary = Color(0xFF68000A),
    primaryContainer = Color(0xFFFF5450),
    onPrimaryContainer = Color(0xFF180001),
    inversePrimary = Color(0xFFC0001C),
    secondary = Color(0xFFFFB3AD),
    onSecondary = Color(0xFF68000A),
    secondaryContainer = Color(0xFF8F1A1D),
    onSecondaryContainer = Color(0xFFFF9E97),
    tertiary = Color(0xFF76D1FC),
    onTertiary = Color(0xFF003547),
    tertiaryContainer = Color(0xFF379BC3),
    onTertiaryContainer = Color(0xFF00070D),
    background = Color(0xFF200F0D),
    onBackground = Color(0xFFFDDBD7),
    surface = Color(0xFF200F0D),
    onSurface = Color(0xFFFDDBD7),
    surfaceVariant = Color(0xFF5D3F3D),
    onSurfaceVariant = Color(0xFFE7BCB9),
    surfaceTint = Color(0xFFFFB3AD),
    inverseSurface = Color(0xFFFDDBD7),
    inverseOnSurface = Color(0xFF402B29),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFAE8884),
    outlineVariant = Color(0xFF5D3F3D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF4A3432),
    surfaceContainer = Color(0xFF2D1B19),
    surfaceContainerHigh = Color(0xFF392523),
    surfaceContainerHighest = Color(0xFF452F2E),
    surfaceContainerLow = Color(0xFF291715),
    surfaceContainerLowest = Color(0xFF1A0A09),
    surfaceDim = Color(0xFF200F0D),
)

@Immutable
data class HappiExtraColors(val success: Color, val warning: Color, val tagPalette: List<Color>)

internal val LightExtraColors = HappiExtraColors(
    success = Color(0xFF1E8E3E),
    warning = Color(0xFFB06000),
    tagPalette = listOf(
        Color(0xFF006483),
        Color(0xFFAD3130),
        Color(0xFF1E8E3E),
        Color(0xFFB06000),
        Color(0xFF6A3AB2),
        Color(0xFF0B5FA5),
    ),
)

internal val DarkExtraColors = HappiExtraColors(
    success = Color(0xFF6DD58C),
    warning = Color(0xFFFFB86B),
    tagPalette = listOf(
        Color(0xFF76D1FC),
        Color(0xFFFFB3AD),
        Color(0xFF6DD58C),
        Color(0xFFFFB86B),
        Color(0xFFC7B2FF),
        Color(0xFFA7C8FF),
    ),
)

val LocalHappiColors = staticCompositionLocalOf { LightExtraColors }
