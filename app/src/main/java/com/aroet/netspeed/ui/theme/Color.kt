package com.aroet.netspeed.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.aroet.netspeed.data.Accent

@Immutable
data class Palette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardHigh: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val down: Color,
    val up: Color,
    val onAccent: Color,
    val warn: Color,
    val danger: Color,
    val tickOff: Color,
)

fun buildPalette(
    dark: Boolean,
    accent: Accent,
    pureBlack: Boolean,
    dynamicDown: Color? = null,
    dynamicUp: Color? = null,
): Palette {
    val down = dynamicDown ?: Color(if (dark) accent.downDark else accent.downLight)
    val up = dynamicUp ?: Color(if (dark) accent.upDark else accent.upLight)
    return if (dark) {
        Palette(
            isDark = true,
            bg = if (pureBlack) Color(0xFF000000) else Color(0xFF1F1E1D),
            card = if (pureBlack) Color(0xFF12110F) else Color(0xFF282724),
            cardHigh = if (pureBlack) Color(0xFF1F1E1B) else Color(0xFF34322E),
            line = if (pureBlack) Color(0xFF2A2925) else Color(0xFF3D3B36),
            text = Color(0xFFF5F4EE),
            muted = Color(0xFFADAA9F),
            down = down,
            up = up,
            onAccent = Color(0xFF1F1E1D),
            warn = Color(0xFFE3B562),
            danger = Color(0xFFF08078),
            tickOff = if (pureBlack) Color(0xFF24231F) else Color(0xFF3A3833),
        )
    } else {
        Palette(
            isDark = false,
            bg = Color(0xFFFAF9F5),
            card = Color(0xFFFFFFFF),
            cardHigh = Color(0xFFF0EEE6),
            line = Color(0xFFE8E5DA),
            text = Color(0xFF1F1E1D),
            muted = Color(0xFF6B6961),
            down = down,
            up = up,
            onAccent = Color(0xFFFFFFFF),
            warn = Color(0xFF9A6700),
            danger = Color(0xFFB3362D),
            tickOff = Color(0xFFEBE8DE),
        )
    }
}

val LocalPalette = staticCompositionLocalOf { buildPalette(true, Accent.Clay, false) }

object Ink {
    val colors: Palette
        @Composable
        @ReadOnlyComposable
        get() = LocalPalette.current
}
