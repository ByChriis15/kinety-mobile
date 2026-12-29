package com.apps.kinety_mobile.platform

import platform.UIKit.UIView

/**
 * Puente WebRTC solo-recepción para Revisión Remota en iOS.
 * La implementación concreta vive en Swift (`IosWebRtcBridge.swift`) usando el paquete SwiftPM `WebRTC`,
 * y se registra al arrancar la app en `IosRtcRegistry.factory`.
 */
interface IosRtcEngine {
    fun handleRemoteOffer(sdp: String, hostPeerId: String, iceServersJson: String)
    fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int)
    fun resetPeer()
    fun createVideoView(): UIView
    fun captureCurrentFramePng(onResult: (ByteArray?) -> Unit)
    fun dispose()
}

interface IosRtcEngineFactory {
    fun create(
        onStateChange: (String) -> Unit,
        onHasVideoTrack: (Boolean) -> Unit,
        onLocalAnswer: (sdp: String, hostPeerId: String) -> Unit,
        onLocalIceCandidate: (candidate: String, sdpMid: String?, sdpMLineIndex: Int, hostPeerId: String) -> Unit
    ): IosRtcEngine
}

object IosRtcRegistry {
    var factory: IosRtcEngineFactory? = null
}
