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
            bg = if (pureBlack) Color(0xFF000000) else Color(0xFF0A0E14),
            card = if (pureBlack) Color(0xFF0D1015) else Color(0xFF121923),
            cardHigh = if (pureBlack) Color(0xFF181C22) else Color(0xFF1A2330),
            line = if (pureBlack) Color(0xFF222831) else Color(0xFF263242),
            text = Color(0xFFE9EEF5),
            muted = Color(0xFF8D9BAD),
            down = down,
            up = up,
            onAccent = Color(0xFF0A0E14),
            warn = Color(0xFFFFB84D),
            danger = Color(0xFFFF6B6B),
            tickOff = if (pureBlack) Color(0xFF1B2028) else Color(0xFF202A38),
        )
    } else {
        Palette(
            isDark = false,
            bg = Color(0xFFF2F4F8),
            card = Color(0xFFFFFFFF),
            cardHigh = Color(0xFFE9EDF3),
            line = Color(0xFFDCE2EA),
            text = Color(0xFF0F1722),
            muted = Color(0xFF5F6B7A),
            down = down,
            up = up,
            onAccent = Color(0xFFFFFFFF),
            warn = Color(0xFFB87300),
            danger = Color(0xFFD64545),
            tickOff = Color(0xFFD5DCE6),
        )
    }
}

val LocalPalette = staticCompositionLocalOf { buildPalette(true, Accent.Ultramarine, false) }

object Ink {
    val colors: Palette
        @Composable
        @ReadOnlyComposable
        get() = LocalPalette.current
}
