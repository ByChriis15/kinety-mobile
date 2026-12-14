package com.apps.kinety_mobile.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Mapa de háptica de Kinety. Cada evento tiene su vibración y nunca es la única señal:
 * siempre hay un cambio visible. Se apaga desde Ajustes → «Vibración».
 *
 * - [tap]: toque ligero en controles que cambian algo (chips, pestañas, segmentos).
 * - [toggle]: interruptores y casillas.
 * - [confirm]: acción completada (issue hecha, guardado, enviado).
 * - [reject]: acción rechazada o error.
 * - [longPress]: abrir menú contextual.
 * - [threshold]: un gesto cruza el punto de acción (deslizar fila, refrescar).
 */
@Stable
class KinetyHaptics internal constructor(
    private val feedback: HapticFeedback,
    private val enabled: Boolean
) {
    private fun play(type: HapticFeedbackType) {
        if (enabled) feedback.performHapticFeedback(type)
    }

    fun tap() = play(HapticFeedbackType.SegmentTick)
    fun toggle(on: Boolean) = play(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
    fun confirm() = play(HapticFeedbackType.Confirm)
    fun reject() = play(HapticFeedbackType.Reject)
    fun longPress() = play(HapticFeedbackType.LongPress)
    fun threshold() = play(HapticFeedbackType.GestureThresholdActivate)
}

@Composable
fun rememberKinetyHaptics(): KinetyHaptics {
    val feedback = LocalHapticFeedback.current
    val enabled = LocalHapticsEnabled.current
    return remember(feedback, enabled) { KinetyHaptics(feedback, enabled) }
}
