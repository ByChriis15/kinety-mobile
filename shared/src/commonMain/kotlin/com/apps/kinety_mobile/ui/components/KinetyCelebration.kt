package com.apps.kinety_mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.apps.kinety_mobile.ui.theme.KinetyMotion
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import kotlinx.coroutines.delay

/** Mensaje de un hito real (proyecto terminado, bandeja vacía). No usar para acciones comunes. */
data class CelebrationMessage(val title: String, val message: String)

@Stable
class CelebrationState {
    var current by mutableStateOf<CelebrationMessage?>(null)
        private set

    fun celebrate(title: String, message: String) {
        current = CelebrationMessage(title, message)
    }

    fun dismiss() {
        current = null
    }
}

@Composable
fun rememberCelebrationState(): CelebrationState = remember { CelebrationState() }

/**
 * Micro-celebración: un check que se asienta con resorte, una frase y vibración de confirmación.
 * Dura menos de dos segundos y no bloquea los toques.
 */
@Composable
fun KinetyCelebrationHost(state: CelebrationState, modifier: Modifier = Modifier) {
    val haptics = rememberKinetyHaptics()
    val message = state.current
    LaunchedEffect(message) {
        if (message != null) {
            haptics.confirm()
            delay(1800)
            state.dismiss()
        }
    }
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(KinetyMotion.tween<Float>(KinetyMotion.STATE)) + scaleIn(KinetyMotion.bouncy<Float>(), initialScale = 0.85f),
        exit = fadeOut(KinetyMotion.tween<Float>(KinetyMotion.MICRO)) + scaleOut(KinetyMotion.tween<Float>(KinetyMotion.MICRO), targetScale = 0.95f),
        modifier = modifier.fillMaxSize()
    ) {
        val shown = remember(message) { message } ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(KinetyRadius.dialog)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f))
                    .padding(horizontal = KinetySpacing.xxl, vertical = KinetySpacing.xl)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                KinetyIllustrationArt(KinetyIllustration.Done, size = 88.dp)
                Spacer(Modifier.height(KinetySpacing.md))
                Text(shown.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                Spacer(Modifier.height(KinetySpacing.xs))
                Text(shown.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}
