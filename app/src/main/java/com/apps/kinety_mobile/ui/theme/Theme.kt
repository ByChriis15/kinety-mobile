package com.apps.kinety_mobile.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode(
    val displayName: String,
    val subtitle: String,
    val swatchBg: Color,
    val swatchPrimary: Color,
    val isDark: Boolean? = null
) {
    MERLOT_NOIR("Merlot Noir", "Oscuro", MerlotBackground, MerlotPrimary, true),
    PEARL_SILVER("Pearl Silver", "Claro", PearlBackground, PearlPrimary, false),
    BLVCK_TANGERINE("Blvck Tangerine", "Obsidiana", BlvckBackground, BlvckPrimary, true),
    PORCELAIN_TANGERINE("Porcelain", "Estudio", PorcelainBackground, PorcelainPrimary, false),
    NIGHT_FURY("Night Fury", "Azabache", NightFuryBackground, NightFuryPrimary, true),
    ELECTRIC_MAGENTA("Electric Magenta", "Neón", MagentaBackground, MagentaPrimary, true),
    QINGHUA_LIGHT("Qinghua", "Porcelana", QinghuaBackground, QinghuaPrimary, false),
    QINGHUA_NIGHT("Qinghua Night", "Índigo", QinghuaNightBackground, QinghuaNightPrimary, true),
    HALLOWEEN("Halloween", "Ámbar", HalloweenBackground, HalloweenPrimary, true),
    CHRISTMAS("Navidad", "Pino & Oro", ChristmasBackground, ChristmasPrimary, true),
    SYSTEM("Sistema", "Auto", Color(0xFF1F242D), MerlotPrimary, null);

    companion object {
        fun fromName(raw: String?): AppThemeMode {
            return entries.firstOrNull { it.name == raw } ?: MERLOT_NOIR
        }
    }
}

@Immutable
data class KinetyExtraColors(
    val backgroundRaised: Color,
    val popover: Color,
    val accentGlow: Color,
    val accentSecondary: Color,
    val topBevel: Color,
    val isDark: Boolean
)

val LocalKinetyColors = staticCompositionLocalOf {
    KinetyExtraColors(
        backgroundRaised = MerlotBackgroundRaised,
        popover = MerlotPopover,
        accentGlow = MerlotPrimaryGlow,
        accentSecondary = MerlotAccent2,
        topBevel = Color.White.copy(alpha = 0.14f),
        isDark = true
    )
}

private data class KinetyPalette(
    val colorScheme: ColorScheme,
    val extra: KinetyExtraColors
)

private fun paletteFor(mode: AppThemeMode, systemDark: Boolean): KinetyPalette {
    val resolved = if (mode == AppThemeMode.SYSTEM) {
        if (systemDark) AppThemeMode.MERLOT_NOIR else AppThemeMode.PEARL_SILVER
    } else mode

    return when (resolved) {
        AppThemeMode.MERLOT_NOIR -> KinetyPalette(
            darkColorScheme(
                primary = MerlotPrimary,
                onPrimary = MerlotOnPrimary,
                primaryContainer = MerlotAccent2,
                onPrimaryContainer = MerlotOnPrimary,
                secondary = MerlotPopover,
                onSecondary = MerlotForeground,
                background = MerlotBackground,
                onBackground = MerlotForeground,
                surface = MerlotBackgroundRaised,
                onSurface = MerlotForeground,
                surfaceVariant = MerlotCard,
                onSurfaceVariant = MerlotMutedForeground,
                error = MerlotDestructive,
                onError = MerlotOnPrimary,
                outline = MerlotBorder,
                outlineVariant = MerlotBorderSubtle
            ),
            KinetyExtraColors(MerlotBackgroundRaised, MerlotPopover, MerlotPrimaryGlow, MerlotAccent2, Color.White.copy(alpha = 0.12f), true)
        )
        AppThemeMode.PEARL_SILVER -> KinetyPalette(
            lightColorScheme(
                primary = PearlPrimary,
                onPrimary = PearlOnPrimary,
                primaryContainer = PearlAccent2,
                onPrimaryContainer = PearlOnPrimary,
                secondary = PearlAccent,
                onSecondary = PearlForeground,
                background = PearlBackground,
                onBackground = PearlForeground,
                surface = PearlBackgroundRaised,
                onSurface = PearlForeground,
                surfaceVariant = PearlCard,
                onSurfaceVariant = PearlMutedForeground,
                error = PearlDestructive,
                onError = Color.White,
                outline = PearlBorder,
                outlineVariant = PearlBorderSubtle
            ),
            KinetyExtraColors(PearlBackgroundRaised, PearlPopover, PearlPrimaryGlow, PearlAccent2, Color.White.copy(alpha = 0.65f), false)
        )
        AppThemeMode.ELECTRIC_MAGENTA -> KinetyPalette(
            darkColorScheme(
                primary = MagentaPrimary,
                onPrimary = MagentaOnPrimary,
                primaryContainer = MagentaAccent2,
                onPrimaryContainer = Color.White,
                secondary = MagentaPopover,
                onSecondary = MagentaForeground,
                background = MagentaBackground,
                onBackground = MagentaForeground,
                surface = MagentaBackgroundRaised,
                onSurface = MagentaForeground,
                surfaceVariant = MagentaCard,
                onSurfaceVariant = MagentaMutedForeground,
                error = MagentaDestructive,
                onError = MagentaOnPrimary,
                outline = MagentaBorder,
                outlineVariant = MagentaBorder
            ),
            KinetyExtraColors(MagentaBackgroundRaised, MagentaPopover, MagentaPrimaryGlow, MagentaAccent2, Color.White.copy(alpha = 0.14f), true)
        )
        AppThemeMode.BLVCK_TANGERINE -> KinetyPalette(
            darkColorScheme(
                primary = BlvckPrimary,
                onPrimary = BlvckOnPrimary,
                primaryContainer = BlvckAccent2,
                onPrimaryContainer = Color.White,
                secondary = BlvckPopover,
                onSecondary = BlvckForeground,
                background = BlvckBackground,
                onBackground = BlvckForeground,
                surface = BlvckBackgroundRaised,
                onSurface = BlvckForeground,
                surfaceVariant = BlvckCard,
                onSurfaceVariant = BlvckMutedForeground,
                error = BlvckDestructive,
                onError = Color.White,
                outline = BlvckBorder,
                outlineVariant = BlvckBorder
            ),
            KinetyExtraColors(BlvckBackgroundRaised, BlvckPopover, BlvckPrimaryGlow, BlvckAccent2, Color.White.copy(alpha = 0.12f), true)
        )
        AppThemeMode.PORCELAIN_TANGERINE -> KinetyPalette(
            lightColorScheme(
                primary = PorcelainPrimary,
                onPrimary = PorcelainOnPrimary,
                primaryContainer = PorcelainAccent2,
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFECEFF3),
                onSecondary = PorcelainForeground,
                background = PorcelainBackground,
                onBackground = PorcelainForeground,
                surface = PorcelainBackgroundRaised,
                onSurface = PorcelainForeground,
                surfaceVariant = PorcelainCard,
                onSurfaceVariant = PorcelainMutedForeground,
                error = PorcelainDestructive,
                onError = Color.White,
                outline = PorcelainBorder,
                outlineVariant = PorcelainBorder
            ),
            KinetyExtraColors(PorcelainBackgroundRaised, PorcelainPopover, PorcelainPrimaryGlow, PorcelainAccent2, Color.White.copy(alpha = 0.7f), false)
        )
        AppThemeMode.NIGHT_FURY -> KinetyPalette(
            darkColorScheme(
                primary = NightFuryPrimary,
                onPrimary = NightFuryOnPrimary,
                primaryContainer = NightFuryAccent2,
                onPrimaryContainer = NightFuryOnPrimary,
                secondary = NightFuryPopover,
                onSecondary = NightFuryForeground,
                background = NightFuryBackground,
                onBackground = NightFuryForeground,
                surface = NightFuryBackgroundRaised,
                onSurface = NightFuryForeground,
                surfaceVariant = NightFuryCard,
                onSurfaceVariant = NightFuryMutedForeground,
                error = NightFuryDestructive,
                onError = Color.White,
                outline = NightFuryBorder,
                outlineVariant = NightFuryBorder
            ),
            KinetyExtraColors(NightFuryBackgroundRaised, NightFuryPopover, NightFuryPrimaryGlow, NightFuryAccent2, Color.White.copy(alpha = 0.12f), true)
        )
        AppThemeMode.HALLOWEEN -> KinetyPalette(
            darkColorScheme(
                primary = HalloweenPrimary,
                onPrimary = HalloweenOnPrimary,
                primaryContainer = HalloweenAccent2,
                onPrimaryContainer = Color.White,
                secondary = HalloweenPopover,
                onSecondary = HalloweenForeground,
                background = HalloweenBackground,
                onBackground = HalloweenForeground,
                surface = HalloweenBackgroundRaised,
                onSurface = HalloweenForeground,
                surfaceVariant = HalloweenCard,
                onSurfaceVariant = HalloweenMutedForeground,
                error = HalloweenDestructive,
                onError = Color.White,
                outline = HalloweenBorder,
                outlineVariant = HalloweenBorder
            ),
            KinetyExtraColors(HalloweenBackgroundRaised, HalloweenPopover, HalloweenPrimaryGlow, HalloweenAccent2, Color.White.copy(alpha = 0.12f), true)
        )
        AppThemeMode.CHRISTMAS -> KinetyPalette(
            darkColorScheme(
                primary = ChristmasPrimary,
                onPrimary = ChristmasOnPrimary,
                primaryContainer = ChristmasAccent2,
                onPrimaryContainer = Color.White,
                secondary = ChristmasPopover,
                onSecondary = ChristmasForeground,
                background = ChristmasBackground,
                onBackground = ChristmasForeground,
                surface = ChristmasBackgroundRaised,
                onSurface = ChristmasForeground,
                surfaceVariant = ChristmasCard,
                onSurfaceVariant = ChristmasMutedForeground,
                error = ChristmasDestructive,
                onError = Color.White,
                outline = ChristmasBorder,
                outlineVariant = ChristmasBorder
            ),
            KinetyExtraColors(ChristmasBackgroundRaised, ChristmasPopover, ChristmasPrimaryGlow, ChristmasAccent2, Color.White.copy(alpha = 0.12f), true)
        )
        AppThemeMode.QINGHUA_LIGHT -> KinetyPalette(
            lightColorScheme(
                primary = QinghuaPrimary,
                onPrimary = QinghuaOnPrimary,
                primaryContainer = QinghuaAccent2,
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFE6EDF6),
                onSecondary = QinghuaForeground,
                background = QinghuaBackground,
                onBackground = QinghuaForeground,
                surface = QinghuaBackgroundRaised,
                onSurface = QinghuaForeground,
                surfaceVariant = QinghuaCard,
                onSurfaceVariant = QinghuaMutedForeground,
                error = QinghuaDestructive,
                onError = Color.White,
                outline = QinghuaBorder,
                outlineVariant = QinghuaBorder
            ),
            KinetyExtraColors(QinghuaBackgroundRaised, QinghuaPopover, QinghuaPrimaryGlow, QinghuaAccent2, Color.White.copy(alpha = 0.7f), false)
        )
        AppThemeMode.QINGHUA_NIGHT -> KinetyPalette(
            darkColorScheme(
                primary = QinghuaNightPrimary,
                onPrimary = QinghuaNightOnPrimary,
                primaryContainer = QinghuaNightAccent2,
                onPrimaryContainer = QinghuaNightOnPrimary,
                secondary = QinghuaNightPopover,
                onSecondary = QinghuaNightForeground,
                background = QinghuaNightBackground,
                onBackground = QinghuaNightForeground,
                surface = QinghuaNightBackgroundRaised,
                onSurface = QinghuaNightForeground,
                surfaceVariant = QinghuaNightCard,
                onSurfaceVariant = QinghuaNightMutedForeground,
                error = QinghuaNightDestructive,
                onError = Color.White,
                outline = QinghuaNightBorder,
                outlineVariant = QinghuaNightBorder
            ),
            KinetyExtraColors(QinghuaNightBackgroundRaised, QinghuaNightPopover, QinghuaNightPrimaryGlow, QinghuaNightAccent2, Color.White.copy(alpha = 0.14f), true)
        )
        AppThemeMode.SYSTEM -> paletteFor(AppThemeMode.MERLOT_NOIR, systemDark)
    }
}

@Composable
fun KinetyTheme(
    themeMode: AppThemeMode = AppThemeMode.MERLOT_NOIR,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val palette = paletteFor(themeMode, systemDark)
    val isDark = palette.extra.isDark

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalKinetyColors provides palette.extra) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            typography = Typography,
            content = content
        )
    }
}
