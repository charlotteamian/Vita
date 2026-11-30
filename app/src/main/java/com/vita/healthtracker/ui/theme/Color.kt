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
val VitaLightBackground = Color(0xFFF5F7FB)
val VitaLightSurface = Color(0xFFFFFFFF)
val VitaLightSurfaceVariant = Color(0xFFEBF0F8)
val VitaLightOutline = Color(0xFFD0D9E8)

val VitaLightPrimary = Color(0xFF1565C0)
val VitaLightOnPrimary = Color(0xFFFFFFFF)
val VitaLightSecondary = Color(0xFFC23B6B)
val VitaLightOnSecondary = Color(0xFFFFFFFF)
val VitaLightTertiary = Color(0xFF2E7D4F)
val VitaLightOnTertiary = Color(0xFFFFFFFF)
val VitaLightError = Color(0xFFC62828)
val VitaLightOnError = Color(0xFFFFFFFF)
val VitaLightHeart = Color(0xFFD8346B)
val VitaLightActive = Color(0xFFC77700)

val VitaLightOnBackground = Color(0xFF111827)
val VitaLightOnSurfaceMuted = Color(0xFF52607A)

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
            VitaLightSurfaceVariant.copy(alpha = 0.72f),
        ),
    ),
    primaryAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightPrimary.copy(alpha = 0.10f),
            VitaLightSurface,
        ),
    ),
    heartAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightHeart.copy(alpha = 0.10f),
            VitaLightSurface,
        ),
    ),
    sleepAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightTertiary.copy(alpha = 0.10f),
            VitaLightSurface,
        ),
    ),
    cycleAccent = Brush.linearGradient(
        colors = listOf(
            VitaLightSecondary.copy(alpha = 0.10f),
            VitaLightPrimary.copy(alpha = 0.04f),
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
