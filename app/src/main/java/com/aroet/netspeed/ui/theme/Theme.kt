package com.aroet.netspeed.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.ThemeMode

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun InetSpeedTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val dynamicScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.dynamicColor) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val palette = buildPalette(
        dark = dark,
        accent = settings.accent,
        pureBlack = settings.pureBlack && dark,
        dynamicDown = dynamicScheme?.primary,
        dynamicUp = dynamicScheme?.tertiary,
    )

    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.down, onPrimary = palette.onAccent,
            secondary = palette.up, onSecondary = palette.onAccent,
            background = palette.bg, onBackground = palette.text,
            surface = palette.card, onSurface = palette.text,
            surfaceVariant = palette.cardHigh, onSurfaceVariant = palette.muted,
            outline = palette.line, error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.down, onPrimary = palette.onAccent,
            secondary = palette.up, onSecondary = palette.onAccent,
            background = palette.bg, onBackground = palette.text,
            surface = palette.card, onSurface = palette.text,
            surfaceVariant = palette.cardHigh, onSurfaceVariant = palette.muted,
            outline = palette.line, error = palette.danger,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
