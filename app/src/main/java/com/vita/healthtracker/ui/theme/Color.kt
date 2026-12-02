package com.vita.healthtracker.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ─── Dark Palette (Vita default #06080F) ──────────────────────
val VitaBackground = Color(0xFF06080F)
val VitaSurface = Color(0xFF0E1320)
val VitaSurfaceVariant = Color(0xFF161C2E)
val VitaOutline = Color(0xFF2A3149)

val VitaPrimary = Color(0xFF7CC4FF)         // Steps / primary actions
val VitaSecondary = Color(0xFFF7A8C0)       // Cycle
val VitaTertiary = Color(0xFFB8E0B8)        // Sleep / connected
val VitaError = Color(0xFFFF6B6B)
val VitaHeart = Color(0xFFFF7CA3)           // Heart rate
val VitaActive = Color(0xFFFFC678)          // Calories / activity

val VitaOnBackground = Color(0xFFE7EAF3)
val VitaOnSurfaceMuted = Color(0xFF8A94B0)

// ─── Light Palette ────────────────────────────────────────────
val VitaLightBackground = Color(0xFFF2F5FA)
val VitaLightSurface = Color(0xFFFFFFFF)
val VitaLightSurfaceVariant = Color(0xFFE7EDF6)
val VitaLightOutline = Color(0xFFCAD4E4)

val VitaLightPrimary = Color(0xFF1565C0)
val VitaLightOnPrimary = Color(0xFFFFFFFF)
val VitaLightSecondary = Color(0xFFC2255C)
val VitaLightOnSecondary = Color(0xFFFFFFFF)
val VitaLightTertiary = Color(0xFF1F7A48)
val VitaLightOnTertiary = Color(0xFFFFFFFF)
val VitaLightError = Color(0xFFC62828)
val VitaLightOnError = Color(0xFFFFFFFF)
val VitaLightHeart = Color(0xFFC92A5B)
val VitaLightActive = Color(0xFFB35C00)
val VitaLightWarning = Color(0xFFC84B0F)
val VitaLightCyan = Color(0xFF0D7A7E)
val VitaLightFertileGreen = Color(0xFF2E7D32)
val VitaLightWalkGreen = Color(0xFF1E8E5A)
val VitaLightCycleGreen = Color(0xFF168A4A)

val VitaLightOnBackground = Color(0xFF111827)
val VitaLightOnSurfaceMuted = Color(0xFF4B5568)

// ─── Theme-Aware Semantic Colors ──────────────────────────────

@Immutable
data class VitaSemanticColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val heart: Color,
    val active: Color,
    val warning: Color,
    val error: Color,
    val cyan: Color,
    val fertileGreen: Color,
    val walkGreen: Color,
    val cycleGreen: Color,
    val onSurfaceMuted: Color,
    val moodUnfilled: Color,
    val buttonOnActive: Color,
    val sleepAwake: Color,
    val sleepRem: Color,
    val sleepLight: Color,
    val sleepDeep: Color,
)

internal val DarkVitaSemanticColors = VitaSemanticColors(
    primary = VitaPrimary,
    secondary = VitaSecondary,
    tertiary = VitaTertiary,
    heart = VitaHeart,
    active = VitaActive,
    warning = Color(0xFFFF9E64),
    error = VitaError,
    cyan = Color(0xFF74D7D3),
    fertileGreen = Color(0xFF66BB6A),
    walkGreen = Color(0xFF61D394),
    cycleGreen = Color(0xFF35C26B),
    onSurfaceMuted = VitaOnSurfaceMuted,
    moodUnfilled = Color(0xFF3A4257),
    buttonOnActive = Color(0xFF1A1205),
    sleepAwake = Color(0xFFFF8A65),
    sleepRem = Color(0xFFB197FC),
    sleepLight = Color(0xFF74C0FC),
    sleepDeep = Color(0xFF3D6BFF),
)

internal val LightVitaSemanticColors = VitaSemanticColors(
    primary = VitaLightPrimary,
    secondary = VitaLightSecondary,
    tertiary = VitaLightTertiary,
    heart = VitaLightHeart,
    active = VitaLightActive,
    warning = VitaLightWarning,
    error = VitaLightError,
    cyan = VitaLightCyan,
    fertileGreen = VitaLightFertileGreen,
    walkGreen = VitaLightWalkGreen,
    cycleGreen = VitaLightCycleGreen,
    onSurfaceMuted = VitaLightOnSurfaceMuted,
    moodUnfilled = Color(0xFFCBD4E3),
    buttonOnActive = Color(0xFFFFFFFF),
    sleepAwake = Color(0xFFD84315),
    sleepRem = Color(0xFF6741D9),
    sleepLight = Color(0xFF1971C2),
    sleepDeep = Color(0xFF2B4ACB),
)

val LocalVitaColors = staticCompositionLocalOf { DarkVitaSemanticColors }

/** Theme-aware semantic colors for charts, status cards, and metrics. */
object VitaColors {
    val primary: Color @Composable get() = LocalVitaColors.current.primary
    val secondary: Color @Composable get() = LocalVitaColors.current.secondary
    val tertiary: Color @Composable get() = LocalVitaColors.current.tertiary
    val heart: Color @Composable get() = LocalVitaColors.current.heart
    val active: Color @Composable get() = LocalVitaColors.current.active
    val warning: Color @Composable get() = LocalVitaColors.current.warning
    val error: Color @Composable get() = LocalVitaColors.current.error
    val cyan: Color @Composable get() = LocalVitaColors.current.cyan
    val fertileGreen: Color @Composable get() = LocalVitaColors.current.fertileGreen
    val walkGreen: Color @Composable get() = LocalVitaColors.current.walkGreen
    val cycleGreen: Color @Composable get() = LocalVitaColors.current.cycleGreen
    val onSurfaceMuted: Color @Composable get() = LocalVitaColors.current.onSurfaceMuted
    val moodUnfilled: Color @Composable get() = LocalVitaColors.current.moodUnfilled
    val buttonOnActive: Color @Composable get() = LocalVitaColors.current.buttonOnActive
    val sleepAwake: Color @Composable get() = LocalVitaColors.current.sleepAwake
    val sleepRem: Color @Composable get() = LocalVitaColors.current.sleepRem
    val sleepLight: Color @Composable get() = LocalVitaColors.current.sleepLight
    val sleepDeep: Color @Composable get() = LocalVitaColors.current.sleepDeep
}

/**
 * Ensures bright pastel colors (such as mood or habit tags designed for dark surfaces)
 * achieve readable contrast when rendered as text or icons on light surfaces.
 */
fun Color.readableOnSurface(isDark: Boolean): Color {
    if (isDark) return this
    val perceivedLum = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    if (perceivedLum <= 0.36f) return this
    val maxC = maxOf(red, green, blue)
    val minC = minOf(red, green, blue)
    val mid = (maxC + minC) / 2f
    val factor = (0.38f / perceivedLum).coerceIn(0.46f, 0.85f)
    fun deepen(channel: Float): Float {
        val boosted = (mid + (channel - mid) * 1.35f).coerceIn(0f, 1f)
        return (boosted * factor).coerceIn(0f, 1f)
    }
    return Color(
        red = deepen(red),
        green = deepen(green),
        blue = deepen(blue),
        alpha = alpha,
    )
}

// ─── Theme-Aware Gradient Palette ─────────────────────────────

@Immutable
data class VitaGradientPalette(
    val cardSurface: Brush,
    val primaryAccent: Brush,
    val heartAccent: Brush,
    val sleepAccent: Brush,
    val cycleAccent: Brush,
    val syncButton: Brush,
)

internal val DarkVitaGradients = VitaGradientPalette(
    cardSurface = Brush.linearGradient(
        colors = listOf(
            VitaSurface,
            VitaSurfaceVariant.copy(alpha = 0.7f),
        ),
    ),
    primaryAccent = Brush.linearGradient(
        colors = listOf(
            VitaPrimary.copy(alpha = 0.15f),
            VitaSurface,
        ),
    ),
    heartAccent = Brush.linearGradient(
        colors = listOf(
            VitaHeart.copy(alpha = 0.12f),
            VitaSurface,
        ),
    ),
    sleepAccent = Brush.linearGradient(
        colors = listOf(
            VitaTertiary.copy(alpha = 0.10f),
            VitaSurface,
        ),
    ),
    cycleAccent = Brush.linearGradient(
        colors = listOf(
            VitaSecondary.copy(alpha = 0.15f),
            VitaPrimary.copy(alpha = 0.05f),
            VitaSurface,
        ),
    ),
    syncButton = Brush.horizontalGradient(
        colors = listOf(
            VitaPrimary,
            VitaPrimary.copy(alpha = 0.8f),
            Color(0xFF5EAAFF),
        ),
    ),
)

internal val LightVitaGradients = VitaGradientPalette(
    cardSurface = Brush.linearGradient(
        colors = listOf(
            VitaLightSurface,
            Color(0xFFF7F9FD),
        ),
    ),
    primaryAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightPrimary.copy(alpha = 0.08f),
            VitaLightSurface,
        ),
    ),
    heartAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightHeart.copy(alpha = 0.08f),
            VitaLightSurface,
        ),
    ),
    sleepAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightTertiary.copy(alpha = 0.08f),
            VitaLightSurface,
        ),
    ),
    cycleAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightSecondary.copy(alpha = 0.08f),
            VitaLightPrimary.copy(alpha = 0.03f),
            VitaLightSurface,
        ),
    ),
    syncButton = Brush.horizontalGradient(
        colors = listOf(
            VitaLightPrimary,
            Color(0xFF1E88E5),
        ),
    ),
)

val LocalVitaGradients = staticCompositionLocalOf { DarkVitaGradients }
val LocalVitaDarkTheme = staticCompositionLocalOf { true }

/** Theme-aware card and accent gradients. */
object VitaGradients {

    /** Generic card diagonal gradient: surface -> surfaceVariant. */
    val cardSurface: Brush
        @Composable get() = LocalVitaGradients.current.cardSurface

    /** Primary accent card gradient (featured cards, quick entry banners). */
    val primaryAccent: Brush
        @Composable get() = LocalVitaGradients.current.primaryAccent

    val heartAccent: Brush
        @Composable get() = LocalVitaGradients.current.heartAccent

    val sleepAccent: Brush
        @Composable get() = LocalVitaGradients.current.sleepAccent

    val cycleAccent: Brush
        @Composable get() = LocalVitaGradients.current.cycleAccent

    /** Sync action button gradient. */
    val syncButton: Brush
        @Composable get() = LocalVitaGradients.current.syncButton

    /** Radial icon glow from accent color to transparent. */
    fun iconGlow(accent: Color): Brush = Brush.radialGradient(
        colors = listOf(
            accent.copy(alpha = 0.20f),
            accent.copy(alpha = 0.05f),
            Color.Transparent,
        ),
    )
}
