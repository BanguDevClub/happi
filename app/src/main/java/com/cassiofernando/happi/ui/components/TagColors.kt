package com.cassiofernando.happi.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.cassiofernando.happi.ui.theme.LocalHappiColors
import java.util.Locale

@Composable
fun tagColor(tag: String): Color {
    val palette = LocalHappiColors.current.tagPalette
    if (palette.isEmpty()) return MaterialTheme.colorScheme.tertiary
    val index = Math.floorMod(tag.lowercase(Locale.ROOT).hashCode(), palette.size)
    return palette[index]
}
