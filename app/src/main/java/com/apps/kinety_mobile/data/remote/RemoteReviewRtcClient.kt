package com.apps.kinety_mobile.data.remote

import android.content.Context
import android.graphics.Bitmap
import com.apps.kinety_mobile.data.model.ReviewIceServerConfig
import com.apps.kinety_mobile.data.model.RtcConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native receive-only WebRTC client for Kinety Mobile Remote Review.
 * Receives live desktop screen video from the web widget without requiring audio/camera permissions.
 */
class RemoteReviewRtcClient(
    context: Context,
    private val onLocalAnswer: (sdp: String, hostPeerId: String) -> Unit,
    private val onLocalIceCandidate: (candidate: String, sdpMid: String?, sdpMLineIndex: Int, hostPeerId: String) -> Unit
) {
    private val appContext = context.applicationContext
    private val eglBase: EglBase = EglBase.create()
    val eglBaseContext: EglBase.Context get() = eglBase.eglBaseContext

    private val peerConnectionFactory: PeerConnectionFactory
    private var peerConnection: PeerConnection? = null
    private var currentHostPeerId: String = ""
    private var remoteDescriptionSet = false
    private val pendingRemoteIce = mutableListOf<IceCandidate>()
    private val released = AtomicBoolean(false)

    private val _connectionState = MutableStateFlow(RtcConnectionState.WAITING_HOST)
    val connectionState: StateFlow<RtcConnectionState> = _connectionState.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    init {
        ensureFactoryInitialized(appContext)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(decoderFactory)
            .setVideoEncoderFactory(encoderFactory)
            .createPeerConnectionFactory()
    }

    @Synchronized
    fun handleRemoteOffer(
        sdp: String,
        hostPeerId: String,
        iceServers: List<ReviewIceServerConfig>
    ) {
        if (released.get()) return
        resetPeerInternal(nextState = RtcConnectionState.CONNECTING)
        currentHostPeerId = hostPeerId

        val rtcIceServers = iceServers.mapNotNull { cfg ->
            if (cfg.urls.isEmpty()) return@mapNotNull null
            val builder = PeerConnection.IceServer.builder(cfg.urls)
            if (!cfg.username.isNullOrBlank()) builder.setUsername(cfg.username)
            if (!cfg.credential.isNullOrBlank()) builder.setPassword(cfg.credential)
            builder.createIceServer()
        }.ifEmpty {
            listOf(
                PeerConnection.IceServer.builder(
                    listOf("stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302")
                ).createIceServer()
            )
        }

        val rtcConfig = PeerConnection.RTCConfiguration(rtcIceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = peerConnectionFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _connectionState.value = RtcConnectionState.CONNECTED
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _connectionState.value = RtcConnectionState.DISCONNECTED
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _connectionState.value = RtcConnectionState.FAILED
                    }
                    PeerConnection.IceConnectionState.CLOSED -> {
                        _connectionState.value = RtcConnectionState.WAITING_HOST
                    }
                    else -> Unit
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null && currentHostPeerId.isNotBlank()) {
                    onLocalIceCandidate(
                        candidate.sdp,
                        candidate.sdpMid,
                        candidate.sdpMLineIndex,
                        currentHostPeerId
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

            override fun onAddStream(stream: MediaStream?) {
                val track = stream?.videoTracks?.firstOrNull()
                if (track != null) {
                    track.setEnabled(true)
                    _remoteVideoTrack.value = track
                }
            }

            override fun onRemoveStream(stream: MediaStream?) {
                _remoteVideoTrack.value = null
            }

            override fun onDataChannel(dataChannel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track() as? VideoTrack
                if (track != null) {
                    track.setEnabled(true)
                    _remoteVideoTrack.value = track
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track() as? VideoTrack
                if (track != null) {
                    track.setEnabled(true)
                    _remoteVideoTrack.value = track
                }
            }
        })

        if (pc == null) {
            _connectionState.value = RtcConnectionState.FAILED
            return
        }
        peerConnection = pc

        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                synchronized(this@RemoteReviewRtcClient) {
                    remoteDescriptionSet = true
                    pendingRemoteIce.forEach { pc.addIceCandidate(it) }
                    pendingRemoteIce.clear()
                }
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                onLocalAnswer(desc.description, hostPeerId)
                            }
                        }, desc)
                    }

                    override fun onCreateFailure(error: String?) {
                        _connectionState.value = RtcConnectionState.FAILED
                    }
                }, constraints)
            }

            override fun onSetFailure(error: String?) {
                _connectionState.value = RtcConnectionState.FAILED
            }
        }, remoteDesc)
    }

    @Synchronized
    fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int) {
        if (released.get() || candidate.isBlank()) return
        val ice = IceCandidate(sdpMid ?: "", sdpMLineIndex, candidate)
        val pc = peerConnection
        if (pc != null && remoteDescriptionSet) {
            pc.addIceCandidate(ice)
        } else {
            pendingRemoteIce.add(ice)
        }
    }

    @Synchronized
    fun resetPeer() {
        resetPeerInternal(nextState = RtcConnectionState.WAITING_HOST)
    }

    private fun resetPeerInternal(nextState: RtcConnectionState) {
        _remoteVideoTrack.value = null
        remoteDescriptionSet = false
        pendingRemoteIce.clear()
        currentHostPeerId = ""
        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Exception) {
        }
        peerConnection = null
        _connectionState.value = nextState
    }

    fun captureCurrentFrame(renderer: SurfaceViewRenderer, onCaptured: (Bitmap?) -> Unit) {
        val captured = AtomicBoolean(false)
        lateinit var listener: EglRenderer.FrameListener
        listener = EglRenderer.FrameListener { bitmap ->
            if (captured.compareAndSet(false, true)) {
                try {
                    renderer.removeFrameListener(listener)
                } catch (_: Exception) {
                }
                onCaptured(bitmap)
            }
        }
        try {
            renderer.addFrameListener(listener, 1.0f)
        } catch (_: Exception) {
            if (captured.compareAndSet(false, true)) {
                onCaptured(null)
            }
        }
    }

    @Synchronized
    fun release() {
        if (!released.compareAndSet(false, true)) return
        resetPeerInternal(nextState = RtcConnectionState.IDLE)
        try {
            peerConnectionFactory.dispose()
        } catch (_: Exception) {
        }
        try {
            eglBase.release()
        } catch (_: Exception) {
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }

    companion object {
        @Volatile
        private var initialized = false

        private fun ensureFactoryInitialized(appContext: Context) {
            if (initialized) return
            synchronized(this) {
                if (initialized) return
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
                initialized = true
            }
        }
    }
}
