package com.hitech.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private fun scheme(c: BrutalColors) = if (c.dark) {
    darkColorScheme(
        primary = c.yellow, onPrimary = c.onAccent, secondary = c.pink, background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, error = c.red, onError = c.onAccent, outline = c.ink,
    )
} else {
    lightColorScheme(
        primary = c.yellow, onPrimary = c.onAccent, secondary = c.pink, background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, error = c.red, onError = c.onAccent, outline = c.ink,
    )
}

private val BrutalTypography = Typography(
    bodyLarge = BType.body, bodyMedium = BType.body, bodySmall = BType.small,
    titleLarge = BType.h2, titleMedium = BType.h3, titleSmall = BType.bodyBold,
    headlineLarge = BType.h1, headlineMedium = BType.h2, headlineSmall = BType.h3,
    labelLarge = BType.button, labelMedium = BType.label, labelSmall = BType.label,
)

@Composable
fun HiTechTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkBrutal else LightBrutal
    CompositionLocalProvider(LocalBrutal provides colors) {
        MaterialTheme(colorScheme = scheme(colors), typography = BrutalTypography, content = content)
    }
}

/** Shorthand used everywhere: `B.c.yellow`. */
object B {
    val c: BrutalColors
        @Composable get() = LocalBrutal.current
}
