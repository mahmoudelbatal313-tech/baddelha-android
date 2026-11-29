package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat

/**
 * Builds a complete Material 3 [ColorScheme] from a [BaddelhaPalette], ensuring
 * every M3 component (surfaces, tonal containers, navigation bars, dialogs, badges,
 * and inputs) stays visually cohesive in both Light and Dark modes.
 */
fun baddelhaColorScheme(palette: BaddelhaPalette): ColorScheme {
    return if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.secondary,
            onSecondary = palette.onSecondary,
            secondaryContainer = palette.secondaryContainer,
            onSecondaryContainer = palette.onSecondaryContainer,
            tertiary = palette.accent,
            onTertiary = palette.onAccentSolid,
            tertiaryContainer = palette.accentContainer,
            onTertiaryContainer = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceVariant,
            surfaceContainerHighest = palette.surfaceVariant,
            outline = palette.outline,
            outlineVariant = palette.outline.copy(alpha = 0.5f),
            error = palette.statusDanger,
            onError = BaddelhaWhite,
            errorContainer = palette.statusDangerContainer,
            onErrorContainer = palette.statusDanger,
            inverseSurface = palette.textPrimary,
            inverseOnSurface = palette.background,
            inversePrimary = palette.primaryDark
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.secondary,
            onSecondary = palette.onSecondary,
            secondaryContainer = palette.secondaryContainer,
            onSecondaryContainer = palette.onSecondaryContainer,
            tertiary = palette.accent,
            onTertiary = palette.onAccentSolid,
            tertiaryContainer = palette.accentContainer,
            onTertiaryContainer = palette.onAccent,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.background,
            surfaceContainer = palette.background,
            surfaceContainerHigh = palette.surfaceVariant,
            surfaceContainerHighest = palette.surfaceVariant,
            outline = palette.outline,
            outlineVariant = palette.outline.copy(alpha = 0.55f),
            error = palette.statusDanger,
            onError = BaddelhaWhite,
            errorContainer = palette.statusDangerContainer,
            onErrorContainer = palette.statusDanger,
            inverseSurface = palette.secondary,
            inverseOnSurface = BaddelhaWhite,
            inversePrimary = palette.primaryContainer
        )
    }
}

/**
 * Default BADDELHA Material 3 Light ColorScheme built from the core brand palette:
 * Primary #087D70, Secondary #172D40, Tertiary #F5B942, PrimaryContainer #E8F5EE.
 */
val BaddelhaLightColorScheme: ColorScheme = baddelhaColorScheme(
    paletteFor(BaddelhaThemePreset.BADDELHA_EMERALD, darkTheme = false)
)

/**
 * Default BADDELHA Material 3 Dark ColorScheme harmonized with the brand palette.
 */
val BaddelhaDarkColorScheme: ColorScheme = baddelhaColorScheme(
    paletteFor(BaddelhaThemePreset.BADDELHA_EMERALD, darkTheme = true)
)

@Composable
fun BaddelhaTheme(
    isArabic: Boolean = true,
    darkTheme: Boolean = isSystemInDarkTheme(),
    themePreset: BaddelhaThemePreset = BaddelhaThemePreset.BADDELHA_EMERALD,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themePreset, darkTheme)
    val colorScheme = if (themePreset == BaddelhaThemePreset.BADDELHA_EMERALD) {
        if (darkTheme) BaddelhaDarkColorScheme else BaddelhaLightColorScheme
    } else {
        baddelhaColorScheme(palette)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalBaddelhaPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BaddelhaTypography,
            shapes = BaddelhaShapes
        ) {
            // Guarantees Cairo typography is inherited even by Text composables without an explicit style
            ProvideTextStyle(value = BaddelhaTypography.bodyMedium) {
                content()
            }
        }
    }
}
