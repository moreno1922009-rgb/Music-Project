package com.mochyy.mochymusic.ui.oceans

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.datastore.preferences.core.stringPreferencesKey

internal val OceansPaletteKey = stringPreferencesKey("oceans_palette")
internal val OceanInk = Color(0xFF103346)

// Enum values are persisted. Keep the keys from 0.8.0 when changing the swatches.
internal enum class OceansPalette(val title: String, val background: Color, val panel: Color, val accent: Color) {
    Azul("Espuma de mar", Color(0xFFF1FAFB), Color(0xFFD6F1F2), Color(0xFF006A72)),
    Verde("Laguna", Color(0xFFEEFCF5), Color(0xFFD0F3E3), Color(0xFF00674D)),
    Violeta("Marea violeta", Color(0xFFF8F5FF), Color(0xFFE8E1FA), Color(0xFF6045A5)),
    Rosa("Costa coral", Color(0xFFFFF5F5), Color(0xFFFFE1E5), Color(0xFF9E3456)),
    Dorado("Arena", Color(0xFFFFFAEF), Color(0xFFFFEBCD), Color(0xFF865012)),
    Gris("Bruma", Color(0xFFF5F8FC), Color(0xFFE1E9F3), Color(0xFF3E597A));

    val colors = lightColorScheme(
        primary = accent, onPrimary = Color.White,
        primaryContainer = lerp(panel, accent, .12f), onPrimaryContainer = OceanInk,
        secondary = lerp(accent, OceanInk, .34f), onSecondary = Color.White,
        secondaryContainer = panel, onSecondaryContainer = OceanInk,
        background = background, onBackground = OceanInk,
        surface = background, onSurface = OceanInk, onSurfaceVariant = Color(0xFF426071),
        surfaceVariant = panel, surfaceTint = accent, surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(background, Color.White, .55f), surfaceContainer = Color.White,
        surfaceContainerHigh = lerp(panel, Color.White, .5f), surfaceContainerHighest = panel,
        outline = lerp(OceanInk, panel, .42f), outlineVariant = lerp(panel, accent, .28f),
    )
}

internal val LocalOceansPalette = staticCompositionLocalOf { OceansPalette.Azul }
internal val OceanNavy: Color
    @Composable get() = LocalOceansPalette.current.background
internal val OceanPanel: Color
    @Composable get() = LocalOceansPalette.current.panel
internal val OceanCyan: Color
    @Composable get() = LocalOceansPalette.current.accent
