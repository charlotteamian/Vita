package com.vita.healthtracker.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vita.healthtracker.data.prefs.ThemeMode

private val VitaDarkColors = darkColorScheme(
    primary = VitaPrimary,
    onPrimary = VitaBackground,
    secondary = VitaSecondary,
    onSecondary = VitaBackground,
    tertiary = VitaTertiary,
    onTertiary = VitaBackground,
    background = VitaBackground,
    onBackground = VitaOnBackground,
    surface = VitaSurface,
    onSurface = VitaOnBackground,
    surfaceVariant = VitaSurfaceVariant,
    onSurfaceVariant = VitaOnSurfaceMuted,
    outline = VitaOutline,
    error = VitaError,
    onError = VitaBackground,
)

private val VitaLightColors = lightColorScheme(
    primary = VitaLightPrimary,
    onPrimary = VitaLightOnPrimary,
    secondary = VitaLightSecondary,
    onSecondary = VitaLightOnSecondary,
    tertiary = VitaLightTertiary,
    onTertiary = VitaLightOnTertiary,
    background = VitaLightBackground,
    onBackground = VitaLightOnBackground,
    surface = VitaLightSurface,
    onSurface = VitaLightOnBackground,
    surfaceVariant = VitaLightSurfaceVariant,
    onSurfaceVariant = VitaLightOnSurfaceMuted,
    outline = VitaLightOutline,
    error = VitaLightError,
    onError = VitaLightOnError,
)

@Composable
fun VitaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDarkTheme) VitaDarkColors else VitaLightColors
    val gradients = if (useDarkTheme) DarkVitaGradients else LightVitaGradients
    val semanticColors = if (useDarkTheme) DarkVitaSemanticColors else LightVitaSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDarkTheme
                isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalVitaGradients provides gradients,
        LocalVitaDarkTheme provides useDarkTheme,
        LocalVitaColors provides semanticColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VitaTypography,
            content = content,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
