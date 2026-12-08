package com.mochyy.mochymusic.ui.oceans

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.datastore.preferences.core.stringPreferencesKey

internal val OceansPaletteKey = stringPreferencesKey("oceans_palette")

internal enum class OceansPalette(val title: String, val background: Color, val panel: Color, val accent: Color) {
    Azul("Mar nocturno", Color(0xFF040E22), Color(0xFF0B2343), Color(0xFF05E0F2)),
    Verde("Laguna", Color(0xFF041912), Color(0xFF11382F), Color(0xFF59EFC0)),
    Violeta("Marea violeta", Color(0xFF160E28), Color(0xFF301C4D), Color(0xFFD2ACFF)),
    Rosa("Costa coral", Color(0xFF220D18), Color(0xFF4A2333), Color(0xFFFFA6B3)),
    Dorado("Horizonte dorado", Color(0xFF211408), Color(0xFF47301A), Color(0xFFFFD48E)),
    Gris("Tormenta", Color(0xFF101720), Color(0xFF243446), Color(0xFFC2DFFF)),
    ;

    val colors = darkColorScheme(
        primary = accent, onPrimary = background,
        primaryContainer = lerp(panel, accent, 0.22f), onPrimaryContainer = Color.White,
        secondary = lerp(accent, Color.White, 0.66f), onSecondary = background,
        secondaryContainer = panel, onSecondaryContainer = Color.White,
        background = background, onBackground = Color.White,
        surface = background, onSurface = Color.White, onSurfaceVariant = Color(0xFFC8D3E0),
        surfaceVariant = panel, surfaceTint = accent, surfaceContainerLowest = background,
        surfaceContainerLow = lerp(background, panel, 0.5f), surfaceContainer = panel,
        surfaceContainerHigh = lerp(panel, accent, 0.10f),
        surfaceContainerHighest = lerp(panel, accent, 0.16f),
        outline = lerp(panel, Color.White, 0.42f), outlineVariant = lerp(panel, accent, 0.21f),
    )
}

internal val LocalOceansPalette = staticCompositionLocalOf { OceansPalette.Azul }
internal val OceanNavy: Color
    @Composable get() = LocalOceansPalette.current.background
internal val OceanPanel: Color
    @Composable get() = LocalOceansPalette.current.panel
internal val OceanCyan: Color
    @Composable get() = LocalOceansPalette.current.accent
