package com.apps.kinety_mobile.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.resources.Res
import com.apps.kinety_mobile.resources.inter_bold
import com.apps.kinety_mobile.resources.inter_medium
import com.apps.kinety_mobile.resources.inter_regular
import com.apps.kinety_mobile.resources.inter_semibold
import com.apps.kinety_mobile.resources.jetbrains_mono_medium
import com.apps.kinety_mobile.resources.jetbrains_mono_regular
import org.jetbrains.compose.resources.Font

/**
 * Tipografía de Kinety: Inter para todo el texto y JetBrains Mono para códigos (KIN-190, tkt_…),
 * las mismas familias que la web. Los archivos están en `composeResources/font`.
 */
@Immutable
data class KinetyFonts(val sans: FontFamily, val mono: FontFamily)

val LocalKinetyFonts = staticCompositionLocalOf { KinetyFonts(FontFamily.Default, FontFamily.Monospace) }

/** Familia monoespaciada para códigos e identificadores. */
val KinetyMono: FontFamily
    @Composable @ReadOnlyComposable get() = LocalKinetyFonts.current.mono

@Composable
fun rememberKinetyFonts(): KinetyFonts {
    val sans = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold)
    )
    val mono = FontFamily(
        Font(Res.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(Res.font.jetbrains_mono_medium, FontWeight.Medium)
    )
    return KinetyFonts(sans, mono)
}

/**
 * Escala tipográfica con roles. Usar siempre estos estilos (MaterialTheme.typography.*),
 * nunca `fontSize` suelto:
 * - headlineMedium: título de pantalla («Mi Trabajo»).
 * - titleLarge / titleMedium / titleSmall: títulos de tarjeta, hoja o sección.
 * - bodyLarge / bodyMedium / bodySmall: texto corrido.
 * - labelLarge / labelMedium: botones, chips y etiquetas.
 * - labelSmall: sobretítulos en mayúsculas («PROYECTO»).
 * El espaciado entre letras es casi nulo: Inter ya viene espaciada para pantalla.
 */
fun kinetyTypography(sans: FontFamily): Typography {
    fun style(size: Int, line: Int, weight: FontWeight, tracking: Double) = TextStyle(
        fontFamily = sans,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.sp
    )
    return Typography(
        displayLarge = style(44, 52, FontWeight.Bold, -1.0),
        displayMedium = style(38, 46, FontWeight.Bold, -0.8),
        displaySmall = style(32, 40, FontWeight.Bold, -0.6),
        headlineLarge = style(30, 36, FontWeight.Bold, -0.5),
        headlineMedium = style(27, 34, FontWeight.Bold, -0.4),
        headlineSmall = style(22, 28, FontWeight.SemiBold, -0.25),
        titleLarge = style(19, 26, FontWeight.SemiBold, -0.2),
        titleMedium = style(16, 22, FontWeight.SemiBold, -0.1),
        titleSmall = style(14, 20, FontWeight.SemiBold, 0.0),
        bodyLarge = style(16, 24, FontWeight.Normal, 0.0),
        bodyMedium = style(14, 20, FontWeight.Normal, 0.0),
        bodySmall = style(12, 17, FontWeight.Normal, 0.1),
        labelLarge = style(14, 20, FontWeight.Medium, 0.05),
        labelMedium = style(12, 16, FontWeight.Medium, 0.15),
        labelSmall = style(11, 14, FontWeight.SemiBold, 0.6)
    )
}
