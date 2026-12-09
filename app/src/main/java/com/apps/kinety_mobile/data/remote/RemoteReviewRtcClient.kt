package com.apps.kinety_mobile.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native receive-only WebRTC client for Kinety Mobile Remote Review.
 *
 * All PeerConnection and PeerConnectionFactory mutations are serialized on a single
 * dedicated background executor so:
 *  - WebRTC's native signaling thread can never deadlock against Kotlin locks, and
 *  - Main-thread lifecycle callbacks (e.g., ViewModel.onCleared) never block or ANR.
 */
class RemoteReviewRtcClient(
    context: Context,
    private val onLocalAnswer: (sdp: String, hostPeerId: String) -> Unit,
    private val onLocalIceCandidate: (candidate: String, sdpMid: String?, sdpMLineIndex: Int, hostPeerId: String) -> Unit
) {
    private val appContext = context.applicationContext
    private val eglBase: EglBase = EglBase.create()
    val eglBaseContext: EglBase.Context get() = eglBase.eglBaseContext

    private val rtcExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "KinetyRtcWorker").apply { isDaemon = true }
    }

    // Accessed exclusively on rtcExecutor
    private var peerConnectionFactory: PeerConnectionFactory? = null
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
        rtcExecutor.execute {
            ensureFactoryOnWorker()
        }
    }

    private fun ensureFactoryOnWorker(): PeerConnectionFactory? {
        if (released.get()) return null
        peerConnectionFactory?.let { return it }
        ensureFactoryInitialized(appContext)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val created = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(decoderFactory)
            .setVideoEncoderFactory(encoderFactory)
            .createPeerConnectionFactory()
        peerConnectionFactory = created
        Log.i(TAG, "PeerConnectionFactory initialized")
        return created
    }

    fun handleRemoteOffer(
        sdp: String,
        hostPeerId: String,
        iceServers: List<ReviewIceServerConfig>
    ) {
        if (released.get()) return
        rtcExecutor.execute {
            if (released.get()) return@execute
            Log.i(TAG, "Handling remote offer from host=$hostPeerId (sdpLen=${sdp.length})")
            resetPeerOnWorker(nextState = RtcConnectionState.CONNECTING)
            val factory = ensureFactoryOnWorker() ?: return@execute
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

            val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) {
                    Log.i(TAG, "signalingState=$newState")
                }

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    Log.i(TAG, "iceConnectionState=$newState")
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

                override fun onIceConnectionReceivingChange(receiving: Boolean) {
                    Log.i(TAG, "iceReceiving=$receiving")
                }
                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                    Log.i(TAG, "iceGatheringState=$newState")
                }

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && hostPeerId.isNotBlank()) {
                        Log.i(TAG, "localICE=${candidate.sdp.take(70)}")
                        onLocalIceCandidate(
                            candidate.sdp,
                            candidate.sdpMid,
                            candidate.sdpMLineIndex,
                            hostPeerId
                        )
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onAddStream(stream: MediaStream?) {
                    val track = stream?.videoTracks?.firstOrNull()
                    if (track != null) {
                        Log.i(TAG, "onAddStream videoTrack=${track.id()}")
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
                        Log.i(TAG, "onAddTrack videoTrack=${track.id()}")
                        track.setEnabled(true)
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track() as? VideoTrack
                    if (track != null) {
                        Log.i(TAG, "onTrack videoTrack=${track.id()}")
                        track.setEnabled(true)
                        _remoteVideoTrack.value = track
                    }
                }
            })

            if (pc == null) {
                Log.e(TAG, "createPeerConnection returned null")
                _connectionState.value = RtcConnectionState.FAILED
                return@execute
            }
            peerConnection = pc

            val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdp)
            pc.setRemoteDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    rtcExecutor.execute {
                        if (released.get() || peerConnection !== pc) return@execute
                        Log.i(TAG, "setRemoteDescription(OFFER) success; flushing ${pendingRemoteIce.size} ICE")
                        remoteDescriptionSet = true
                        pendingRemoteIce.forEach { pc.addIceCandidate(it) }
                        pendingRemoteIce.clear()

                        pc.createAnswer(object : SimpleSdpObserver() {
                            override fun onCreateSuccess(desc: SessionDescription?) {
                                if (desc == null) return
                                rtcExecutor.execute {
                                    if (released.get() || peerConnection !== pc) return@execute
                                    pc.setLocalDescription(object : SimpleSdpObserver() {
                                        override fun onSetSuccess() {
                                            Log.i(TAG, "setLocalDescription(ANSWER) success; sending answer (sdpLen=${desc.description.length})")
                                            onLocalAnswer(desc.description, hostPeerId)
                                        }

                                        override fun onSetFailure(error: String?) {
                                            Log.e(TAG, "setLocalDescription(ANSWER) failed: $error")
                                            _connectionState.value = RtcConnectionState.FAILED
                                        }
                                    }, desc)
                                }
                            }

                            override fun onCreateFailure(error: String?) {
                                Log.e(TAG, "createAnswer failed: $error")
                                _connectionState.value = RtcConnectionState.FAILED
                            }
                        }, MediaConstraints())
                    }
                }

                override fun onSetFailure(error: String?) {
                    Log.e(TAG, "setRemoteDescription(OFFER) failed: $error")
                    _connectionState.value = RtcConnectionState.FAILED
                }
            }, remoteDesc)
        }
    }

    fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int) {
        if (released.get() || candidate.isBlank()) return
        rtcExecutor.execute {
            if (released.get()) return@execute
            val ice = IceCandidate(sdpMid ?: "", sdpMLineIndex, candidate)
            val pc = peerConnection
            if (pc != null && remoteDescriptionSet) {
                pc.addIceCandidate(ice)
            } else {
                pendingRemoteIce.add(ice)
            }
        }
    }

    fun resetPeer() {
        if (released.get()) return
        rtcExecutor.execute {
            if (released.get()) return@execute
            resetPeerOnWorker(nextState = RtcConnectionState.WAITING_HOST)
        }
    }

    private fun resetPeerOnWorker(nextState: RtcConnectionState) {
        _remoteVideoTrack.value = null
        remoteDescriptionSet = false
        pendingRemoteIce.clear()
        currentHostPeerId = ""
        val oldPc = peerConnection
        peerConnection = null
        if (oldPc != null) {
            try {
                oldPc.close()
                oldPc.dispose()
            } catch (e: Exception) {
                Log.w(TAG, "Error disposing PeerConnection", e)
            }
        }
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

    /** Non-blocking cleanup safe to call from Main Thread (ViewModel.onCleared). */
    fun release() {
        if (!released.compareAndSet(false, true)) return
        _remoteVideoTrack.value = null
        _connectionState.value = RtcConnectionState.IDLE
        rtcExecutor.execute {
            resetPeerOnWorker(nextState = RtcConnectionState.IDLE)
            try {
                peerConnectionFactory?.dispose()
            } catch (_: Exception) {
            }
            peerConnectionFactory = null
            try {
                eglBase.release()
            } catch (_: Exception) {
            }
            rtcExecutor.shutdown()
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }

    companion object {
        private const val TAG = "RemoteReview"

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
