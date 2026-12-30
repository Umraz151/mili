package com.mili.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import com.mili.app.R
import android.content.Context
import android.content.ContextWrapper

fun Context.findActivity(): android.app.Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

val Inter = FontFamily(Font(R.font.inter))

data class MiliPalette(
    val dark: Boolean,
    val bg: Color,
    val bgAlt: Color,
    val card: Color,
    val cardAlt: Color,
    val border: Color,
    val text: Color,
    val dim: Color,
    val faint: Color,
    val accent: Color,
    val accent2: Color,
    val accent3: Color,
    val good: Color,
    val warn: Color,
    val sheet: Color
)

private val Dark = MiliPalette(
    dark = true,
    bg = Color(0xFF05060A),
    bgAlt = Color(0xFF0B0E16),
    card = Color(0xFF12151F),
    cardAlt = Color(0xFF171B27),
    border = Color(0x1FFFFFFF),
    text = Color(0xFFF2F5FA),
    dim = Color(0xFF9AA3B2),
    faint = Color(0xFF6B7280),
    accent = Color(0xFF22D3EE),
    accent2 = Color(0xFF6366F1),
    accent3 = Color(0xFFA855F7),
    good = Color(0xFF34D399),
    warn = Color(0xFFFBBF24),
    sheet = Color(0xFF101420)
)

private val Light = MiliPalette(
    dark = false,
    bg = Color(0xFFF4F6FB),
    bgAlt = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFF7F9FD),
    border = Color(0x140F172A),
    text = Color(0xFF0F172A),
    dim = Color(0xFF5A6478),
    faint = Color(0xFF8A93A6),
    accent = Color(0xFF0E9BB5),
    accent2 = Color(0xFF4F46E5),
    accent3 = Color(0xFF7C3AED),
    good = Color(0xFF0F9D6E),
    warn = Color(0xFFB45309),
    sheet = Color(0xFFFFFFFF)
)

val LocalMiliPalette = staticCompositionLocalOf { Dark }

@Composable
fun MiliTheme(themeMode: Int, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val palette = if (dark) Dark else Light
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.accent2,
            background = palette.bg,
            surface = palette.card,
            onBackground = palette.text,
            onSurface = palette.text
        )
    } else {
        lightColorScheme(
            primary = palette.accent2,
            secondary = palette.accent3,
            background = palette.bg,
            surface = palette.card,
            onBackground = palette.text,
            onSurface = palette.text
        )
    }
    val view = LocalView.current
    val activity = view.context.findActivity()
    if (activity != null) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    CompositionLocalProvider(LocalMiliPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, content = content)
    }
}
