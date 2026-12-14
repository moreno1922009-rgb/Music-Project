package com.mochyy.mochymusic.ui.oceans

import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.datastore.preferences.core.stringPreferencesKey

internal val OceansPaletteKey = stringPreferencesKey("oceans_palette")
internal val OceanDeepInk = Color(0xFF103346)

// Enum values are persisted. Keep the keys from 0.8.0 when changing the swatches.
internal enum class OceansPalette(val title: String, val background: Color, val panel: Color, val accent: Color, val dark: Boolean = false) {
    Azul("Espuma de mar", Color(0xFFF1FAFB), Color(0xFFD6F1F2), Color(0xFF006A72)),
    Verde("Laguna", Color(0xFFEEFCF5), Color(0xFFD0F3E3), Color(0xFF00674D)),
    Violeta("Marea violeta", Color(0xFFF8F5FF), Color(0xFFE8E1FA), Color(0xFF6045A5)),
    Rosa("Costa coral", Color(0xFFFFF5F5), Color(0xFFFFE1E5), Color(0xFF9E3456)),
    Dorado("Arena", Color(0xFFFFFAEF), Color(0xFFFFEBCD), Color(0xFF865012)),
    Gris("Bruma", Color(0xFFF5F8FC), Color(0xFFE1E9F3), Color(0xFF3E597A)),
    Coral("Coral vivo", Color(0xFFFFEDE3), Color(0xFFFFDBCC), Color(0xFFAA392D)),
    Glaciar("Glaciar", Color(0xFFECF7FF), Color(0xFFD5E9FC), Color(0xFF2459A1)),
    Bosque("Bosque salino", Color(0xFFEDF5E3), Color(0xFFDCEBCF), Color(0xFF345D39)),
    Medianoche("Medianoche", Color(0xFF0C192A), Color(0xFF162B44), Color(0xFF8AD1FF), true),
    Oled("Negro OLED", Color.Black, Color(0xFF121D20), Color(0xFF69E7D3), true),
    Aurora("Aurora", Color(0xFF211833), Color(0xFF35274D), Color(0xFFD9FF9B), true),
    Prisma("Prisma", Color(0xFF202144), Color(0xFF31335B), Color(0xFFFFB2E8), true);

    val colors = if (dark) {
        val foreground = Color(0xFFF2F6FF)
        darkColorScheme(
            primary = accent, onPrimary = background,
            primaryContainer = panel, onPrimaryContainer = foreground,
            secondary = accent, onSecondary = background,
            secondaryContainer = panel, onSecondaryContainer = foreground,
            background = background, onBackground = foreground,
            surface = background, onSurface = foreground,
            surfaceVariant = panel, onSurfaceVariant = lerp(foreground, panel, .20f),
            surfaceContainerLowest = background, surfaceContainerLow = lerp(background, panel, .5f),
            surfaceContainer = panel, surfaceContainerHigh = panel, surfaceContainerHighest = panel,
            outline = lerp(foreground, panel, .46f), outlineVariant = lerp(panel, accent, .30f),
            surfaceTint = accent,
        )
    } else lightColorScheme(
        primary = accent, onPrimary = Color.White,
        primaryContainer = lerp(panel, accent, .12f), onPrimaryContainer = OceanDeepInk,
        secondary = lerp(accent, OceanDeepInk, .34f), onSecondary = Color.White,
        secondaryContainer = panel, onSecondaryContainer = OceanDeepInk,
        background = background, onBackground = OceanDeepInk,
        surface = background, onSurface = OceanDeepInk, onSurfaceVariant = Color(0xFF426071),
        surfaceVariant = panel, surfaceTint = accent, surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(background, Color.White, .55f), surfaceContainer = Color.White,
        surfaceContainerHigh = lerp(panel, Color.White, .5f), surfaceContainerHighest = panel,
        outline = lerp(OceanDeepInk, panel, .42f), outlineVariant = lerp(panel, accent, .28f),
    )
}

internal val LocalOceansPalette = staticCompositionLocalOf { OceansPalette.Azul }
internal val OceanNavy: Color
    @Composable get() = LocalOceansPalette.current.background
internal val OceanPanel: Color
    @Composable get() = LocalOceansPalette.current.panel
internal val OceanCyan: Color
    @Composable get() = LocalOceansPalette.current.accent

internal val OceanInk: Color
    @Composable get() = LocalOceansPalette.current.colors.onSurface
