package com.taki.glassmusic

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// ---------------------------------------------------------------------------
// v1.2 — dark / light theme. ON ("dark mode") = the v1.0–v1.1 dark look;
// OFF = a light theme: light background, same glass controls, same auras
// but lighter, dark text everywhere. Every screen reads colours from
// LocalGlassPalette, so nothing hard-codes white-on-dark any more.
// ---------------------------------------------------------------------------

data class GlassPalette(
    val isDark: Boolean,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val rowBg: Color,
    val rowSelectedBg: Color,
    val chipBg: Color,
    val chipSelectedBg: Color,
    val border: Color,
    val borderSoft: Color,
    val trackBg: Color,
    val trackInactive: Color,
    val backgroundEnd: Color,
    val accent: Color,
    val heart: Color,
)

val DarkPalette = GlassPalette(
    isDark = true,
    text = Color.White,
    textSecondary = Color.White.copy(0.7f),
    textMuted = Color.White.copy(0.55f),
    rowBg = Color.White.copy(0.04f),
    rowSelectedBg = Color.White.copy(0.12f),
    chipBg = Color.White.copy(0.10f),
    chipSelectedBg = Color.White.copy(0.28f),
    border = Color.White.copy(0.25f),
    borderSoft = Color.White.copy(0.20f),
    trackBg = Color.White.copy(0.15f),
    trackInactive = Color.White.copy(0.30f),
    backgroundEnd = Color.Black,
    accent = Color(0xFF7DD3FC),
    heart = Color(0xFFF87171),
)

val LightPalette = GlassPalette(
    isDark = false,
    text = Color(0xFF191924),
    textSecondary = Color(0xFF191924).copy(0.72f),
    textMuted = Color(0xFF191924).copy(0.55f),
    rowBg = Color.Black.copy(0.05f),
    rowSelectedBg = Color.Black.copy(0.09f),
    chipBg = Color.Black.copy(0.07f),
    chipSelectedBg = Color.Black.copy(0.16f),
    border = Color.Black.copy(0.25f),
    borderSoft = Color.Black.copy(0.18f),
    trackBg = Color.Black.copy(0.12f),
    trackInactive = Color.Black.copy(0.20f),
    backgroundEnd = Color(0xFFF3F1FA),
    accent = Color(0xFF0284C7),
    heart = Color(0xFFDC2626),
)

val LocalGlassPalette = staticCompositionLocalOf { DarkPalette }

/** Blend a colour toward white (for light-theme backgrounds / auras). */
fun lighten(c: Color, amount: Float): Color = lerp(c, Color.White, amount)

/** Blend a colour toward black (for the faint dark-mode aura glow). */
fun darken(c: Color, amount: Float): Color = lerp(c, Color.Black, amount)

/** Background gradient colours for the current theme + track. */
fun themeBackgroundColors(track: PlayableTrack, dark: Boolean): List<Color> {
    val palette = if (dark) DarkPalette else LightPalette
    return if (dark) {
        // v1.3 — dark mode is PURE BLACK (#000000). The old gradient bled
        // the track's colours across the whole screen, so dark mode read
        // as purple/violet. The album colour now lives only in the art,
        // the vinyl disc, the glass accents and a faint aura glow — never
        // in the background fill.
        listOf(Color.Black, Color.Black, Color.Black, Color.Black)
    } else {
        listOf(
            lighten(track.colors[0], 0.55f),
            lighten(track.colors[1], 0.55f),
            lighten(track.colors[2], 0.55f),
            palette.backgroundEnd,
        )
    }
}
