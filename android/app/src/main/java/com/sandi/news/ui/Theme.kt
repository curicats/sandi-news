package com.sandi.news.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat

/** One UI palette: grey ground, white cards, system blue. Region colours only mark place. */
data class Palette(
    val bg: Color, val surface: Color, val surface2: Color, val line: Color,
    val fg: Color, val muted: Color, val faint: Color,
    val accent: Color, val onAccent: Color,
    val cn: Color, val gl: Color, val de: Color,
    val cnInk: Color, val glInk: Color, val deInk: Color,
    val ok: Color, val warn: Color, val unv: Color, val bad: Color,
    val dark: Boolean,
) {
    fun region(r: String) = when (r) { "cn" -> cn; "de" -> de; else -> gl }
    fun ink(r: String) = when (r) { "cn" -> cnInk; "de" -> deInk; else -> glInk }
    fun level(l: String) = when (l) { "ok" -> ok; "multi" -> warn; "factcheck" -> bad; else -> unv }
}

val LightPalette = Palette(
    bg = Color(0xFFF2F2F5), surface = Color.White, surface2 = Color(0xFFEBEBEF), line = Color(0xFFE4E4E9),
    fg = Color(0xFF111114), muted = Color(0xFF6C6C75), faint = Color(0xFF9B9BA3),
    accent = Color(0xFF2F6FEB), onAccent = Color.White,
    cn = Color(0xFFE5483D), gl = Color(0xFF2F6FEB), de = Color(0xFFE8A200),
    cnInk = Color(0xFFC4352B), glInk = Color(0xFF2458C6), deInk = Color(0xFF8F6400),
    ok = Color(0xFF15924F), warn = Color(0xFFB86A00), unv = Color(0xFF73737C), bad = Color(0xFFD63A30),
    dark = false,
)

val DarkPalette = Palette(
    bg = Color.Black, surface = Color(0xFF17171A), surface2 = Color(0xFF26262B), line = Color(0xFF2B2B31),
    fg = Color(0xFFF3F3F5), muted = Color(0xFF9D9DA6), faint = Color(0xFF686870),
    accent = Color(0xFF5C96FF), onAccent = Color(0xFF05122B),
    cn = Color(0xFFFF6A5E), gl = Color(0xFF5C96FF), de = Color(0xFFFFC23D),
    cnInk = Color(0xFFFF8A80), glInk = Color(0xFF8DB5FF), deInk = Color(0xFFFFC23D),
    ok = Color(0xFF3DD68C), warn = Color(0xFFFFB224), unv = Color(0xFF9D9DA6), bad = Color(0xFFFF6A5E),
    dark = true,
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun SandiTheme(mode: String, fontScale: Float, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.fg,
        surface = p.bg, onSurface = p.fg, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        surfaceContainer = p.surface, surfaceContainerLow = p.surface, surfaceContainerHigh = p.surface2,
        outline = p.line, outlineVariant = p.line, secondaryContainer = p.surface2,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.fg,
        surface = p.bg, onSurface = p.fg, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        surfaceContainer = p.surface, surfaceContainerLow = p.surface, surfaceContainerHigh = p.surface2,
        outline = p.line, outlineVariant = p.line, secondaryContainer = p.surface2,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.decorView.setBackgroundColor(p.bg.toArgb())
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides p,
        LocalDensity provides Density(density.density, density.fontScale * fontScale),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
