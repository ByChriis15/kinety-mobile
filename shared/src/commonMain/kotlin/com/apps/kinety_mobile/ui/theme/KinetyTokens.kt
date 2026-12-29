package com.apps.kinety_mobile.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Tokens de diseño por rol. Todo componente nuevo usa estos valores; nada de medidas sueltas.
 */
object KinetySpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp

    /** Margen lateral de las pantallas. */
    val screen = 20.dp

    /** Zona táctil mínima (44 pt en iOS, 48 dp en Android: se usa 48). */
    val touchTarget = 48.dp
}

/** Cuatro radios: chips y campos chicos, tarjetas, hojas y diálogos, cápsulas. */
object KinetyRadius {
    val sm = 10.dp
    val md = 16.dp
    val lg = 24.dp
    val small = RoundedCornerShape(sm)
    val card = RoundedCornerShape(md)
    val sheet = RoundedCornerShape(topStart = lg, topEnd = lg)
    val dialog = RoundedCornerShape(lg)
    val pill = RoundedCornerShape(percent = 50)
}

/** Tres niveles de elevación. */
object KinetyElevation {
    val none = 0.dp
    val raised = 2.dp
    val floating = 12.dp
}

/**
 * Movimiento: duraciones por tipo y curvas de entrada/salida.
 * Usar [KinetyMotion.tween] / [KinetyMotion.spring], que respetan «reducir movimiento».
 */
object KinetyMotion {
    const val TAP = 90
    const val MICRO = 160
    const val STATE = 240
    const val SCREEN = 340
    const val SHEET = 380

    /** Entra rápido y frena suave (elementos que aparecen). */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Arranca suave y sale rápido (elementos que se van). */
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Cambios de estado dentro de la pantalla. */
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    @Composable
    @ReadOnlyComposable
    fun <T> tween(durationMillis: Int = STATE, easing: androidx.compose.animation.core.Easing = Standard): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap() else androidx.compose.animation.core.tween(durationMillis, easing = easing)

    /** Resorte para gestos y respuestas al toque: suave, sin rebote exagerado. */
    @Composable
    @ReadOnlyComposable
    fun <T> spring(
        dampingRatio: Float = 0.82f,
        stiffness: Float = Spring.StiffnessMediumLow
    ): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap() else androidx.compose.animation.core.spring(dampingRatio, stiffness)

    /** Resorte con un poco más de vida, para celebraciones y elementos que «se asientan». */
    @Composable
    @ReadOnlyComposable
    fun <T> bouncy(): FiniteAnimationSpec<T> =
        if (LocalReduceMotion.current) snap() else spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)
}

/** true si el sistema pide reducir el movimiento. Lo provee KinetyTheme. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Preferencia del usuario: vibraciones activadas (Ajustes). Lo provee KinetyApp. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

/**
 * Colores con significado, iguales en todos los temas salvo el ajuste claro/oscuro.
 * El color nunca va solo: siempre acompaña un texto o una forma.
 */
@Immutable
data class KinetySemanticColors(
    val success: Color,
    val warning: Color,
    val info: Color,
    val danger: Color,
    val bug: Color,
    val bugContainer: Color,
    val feature: Color,
    val featureContainer: Color,
    val live: Color,
    val avatarPalette: List<Color>
)

private val AvatarPalette = listOf(
    Color(0xFF7C6CF6), Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B),
    Color(0xFFEC4899), Color(0xFFFF6224), Color(0xFF06B6D4)
)

private val SemanticLight = KinetySemanticColors(
    success = Color(0xFF138A5E),
    warning = Color(0xFFB7791F),
    info = Color(0xFF2563EB),
    danger = Color(0xFFC53A3F),
    bug = Color(0xFFE5484D),
    bugContainer = Color(0x1FE5484D),
    feature = Color(0xFF8B5CF6),
    featureContainer = Color(0x1F8B5CF6),
    live = Color(0xFF10B981),
    avatarPalette = AvatarPalette
)

private val SemanticDark = KinetySemanticColors(
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    info = Color(0xFF60A5FA),
    danger = Color(0xFFF87171),
    bug = Color(0xFFE5484D),
    bugContainer = Color(0xFF2B141A),
    feature = Color(0xFF8B5CF6),
    featureContainer = Color(0xFF201833),
    live = Color(0xFF10B981),
    avatarPalette = AvatarPalette
)

fun semanticColorsFor(isDark: Boolean): KinetySemanticColors = if (isDark) SemanticDark else SemanticLight

val LocalKinetySemantic = staticCompositionLocalOf { SemanticDark }
