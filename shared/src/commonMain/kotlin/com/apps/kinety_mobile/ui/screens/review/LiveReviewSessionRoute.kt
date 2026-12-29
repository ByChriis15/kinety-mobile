package com.apps.kinety_mobile.ui.screens.review

import androidx.compose.runtime.Composable

/**
 * Revisión en vivo (WebRTC). En Android usa la implementación nativa con `stream-webrtc-android`;
 * en iOS muestra por ahora una pantalla que explica dónde usarla.
 */
@Composable
expect fun LiveReviewSessionRoute(
    onBack: () -> Unit,
    onOpenIssue: (String) -> Unit
)
