package com.apps.kinety_mobile.ui.screens.review

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.RemoteInspectResult
import com.apps.kinety_mobile.data.model.ReviewFinalizeResult
import com.apps.kinety_mobile.data.model.ReviewIceServerConfig
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.data.model.ReviewSessionItem
import com.apps.kinety_mobile.data.model.ReviewSeverity
import com.apps.kinety_mobile.data.model.ReviewStreamEvent
import com.apps.kinety_mobile.data.model.RtcConnectionState
import com.apps.kinety_mobile.data.remote.KinetyHttpException
import com.apps.kinety_mobile.data.remote.RemoteReviewRtcClient
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.webrtc.EglBase
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.io.ByteArrayOutputStream
import java.util.UUID

data class LiveReviewUiState(
    val isLoading: Boolean = true,
    val session: ReviewSession? = null,
    val items: List<ReviewSessionItem> = emptyList(),
    val hostActive: Boolean = false,
    val activeViewers: Int = 0,
    val rtcState: RtcConnectionState = RtcConnectionState.WAITING_HOST,
    val remoteVideoTrack: VideoTrack? = null,
    val capturedBitmap: Bitmap? = null,
    val isAnnotatorOpen: Boolean = false,
    val isInspectingDom: Boolean = false,
    val inspectedDom: RemoteInspectResult? = null,
    val isSubmittingItem: Boolean = false,
    val isFinalizing: Boolean = false,
    val finalizeResult: ReviewFinalizeResult? = null,
    val isPromoting: Boolean = false,
    val projects: List<Project> = emptyList(),
    val itemThumbnails: Map<String, Bitmap> = emptyMap(),
    val error: String? = null
)

sealed interface LiveReviewEvent {
    data class ShowMessage(val message: String) : LiveReviewEvent
    data class OpenIssue(val issueId: String) : LiveReviewEvent
}

class LiveReviewSessionViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: KinetyRepository,
    rtcClientFactory: (
        onLocalAnswer: (sdp: String, hostPeerId: String) -> Unit,
        onLocalIceCandidate: (candidate: String, sdpMid: String?, sdpMLineIndex: Int, hostPeerId: String) -> Unit
    ) -> RemoteReviewRtcClient
) : ViewModel() {

    private val sessionIdArg: String = savedStateHandle.get<String>("sessionId").orEmpty()
    private val localPeerId: String = "mob_${UUID.randomUUID().toString().replace("-", "").take(10)}"

    private var activeSessionId: String = sessionIdArg
    private var hostPeerId: String = ""
    private var iceServers: List<ReviewIceServerConfig> = listOf(
        ReviewIceServerConfig(urls = listOf("stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302"))
    )
    private var pendingInspectReqId: String? = null
    private var inspectTimeoutJob: Job? = null
    private var streamJob: Job? = null

    private val _uiState = MutableStateFlow(LiveReviewUiState())
    val uiState: StateFlow<LiveReviewUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LiveReviewEvent>(extraBufferCapacity = 6)
    val events: SharedFlow<LiveReviewEvent> = _events.asSharedFlow()

    private val rtcClient: RemoteReviewRtcClient = rtcClientFactory(
        { sdp, targetHostId ->
            viewModelScope.launch {
                val payload = JSONObject().put("type", "answer").put("sdp", sdp).toString()
                val res = repository.sendReviewSessionSignal(
                    sessionId = activeSessionId,
                    type = "answer",
                    senderId = localPeerId,
                    targetId = targetHostId,
                    payloadJson = payload
                )
                Log.i("RemoteReview", "send answer -> ok=${res.isSuccess} err=${res.exceptionOrNull()?.message}")
            }
        },
        { candidate, sdpMid, sdpMLineIndex, targetHostId ->
            viewModelScope.launch {
                val payload = JSONObject().apply {
                    put("candidate", candidate)
                    if (sdpMid != null) put("sdpMid", sdpMid)
                    put("sdpMLineIndex", sdpMLineIndex)
                }.toString()
                val res = repository.sendReviewSessionSignal(
                    sessionId = activeSessionId,
                    type = "ice",
                    senderId = localPeerId,
                    targetId = targetHostId,
                    payloadJson = payload
                )
                if (res.isFailure) {
                    Log.w("RemoteReview", "send ice failed: ${res.exceptionOrNull()?.message}")
                }
            }
        }
    )

    val eglBaseContext: EglBase.Context get() = rtcClient.eglBaseContext

    init {
        viewModelScope.launch {
            repository.projectsFlow.collect { projs ->
                _uiState.update { it.copy(projects = projs) }
            }
        }
        viewModelScope.launch {
            rtcClient.connectionState.collect { st ->
                _uiState.update { it.copy(rtcState = st) }
            }
        }
        viewModelScope.launch {
            rtcClient.remoteVideoTrack.collect { track ->
                _uiState.update { it.copy(remoteVideoTrack = track) }
            }
        }
        loadSessionAndConnect()
    }

    fun loadSessionAndConnect() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val res = repository.getReviewSession(sessionIdArg)
            res.onSuccess { session ->
                activeSessionId = session.id
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        session = session,
                        items = session.items,
                        hostActive = session.screenSharing,
                        activeViewers = session.activeViewers,
                        error = null
                    )
                }
                prefetchThumbnails(session.items)
                if (session.isActive) {
                    startSseStream(session.id)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "No se pudo abrir la sesión de revisión"
                    )
                }
            }
        }
    }

    private fun startSseStream(sessionId: String) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            var retryDelayMs = 2500L
            while (isActive) {
                try {
                    repository.streamReviewSession(
                        sessionId = sessionId,
                        peerId = localPeerId,
                        onEvent = { ev ->
                            retryDelayMs = 2500L
                            handleStreamEvent(ev)
                        }
                    )
                } catch (httpErr: KinetyHttpException) {
                    if (httpErr.code == 401 || httpErr.code == 403 || httpErr.code == 404) {
                        _events.tryEmit(
                            LiveReviewEvent.ShowMessage(
                                httpErr.message ?: "Conexión cerrada (HTTP ${httpErr.code})"
                            )
                        )
                        break
                    }
                } catch (_: Exception) {
                    // Transient network drop: retry with exponential backoff
                }
                if (_uiState.value.session?.isActive != true) break
                delay(retryDelayMs)
                retryDelayMs = (retryDelayMs * 2L).coerceAtMost(15_000L)
            }
        }
    }

    private fun handleStreamEvent(event: ReviewStreamEvent) {
        when (event) {
            is ReviewStreamEvent.Connected -> {
                Log.i("RemoteReview", "SSE connected hostActive=${event.hostActive} hostPeerId=${event.hostPeerId} viewers=${event.activeViewers}")
                if (event.iceServers.isNotEmpty()) {
                    iceServers = event.iceServers
                }
                if (event.hostPeerId.isNotBlank()) {
                    hostPeerId = event.hostPeerId
                }
                _uiState.update {
                    it.copy(
                        hostActive = event.hostActive,
                        activeViewers = event.activeViewers
                    )
                }
                announceViewerJoin()
            }

            is ReviewStreamEvent.ItemAdded -> {
                val item = event.item
                _uiState.update { state ->
                    if (state.items.any { it.id == item.id }) state
                    else state.copy(items = state.items + item)
                }
                prefetchThumbnails(listOf(item))
            }

            is ReviewStreamEvent.ItemRemoved -> {
                _uiState.update { state ->
                    state.copy(items = state.items.filterNot { it.id == event.itemId })
                }
            }

            is ReviewStreamEvent.SessionFinalized -> {
                rtcClient.resetPeer()
                val curSession = _uiState.value.session
                _uiState.update { state ->
                    state.copy(
                        hostActive = false,
                        session = state.session?.copy(
                            status = "finalized",
                            consolidatedTicketId = event.ticketId.ifBlank { state.session.consolidatedTicketId }
                        ),
                        finalizeResult = state.finalizeResult ?: ReviewFinalizeResult(
                            sessionId = activeSessionId,
                            sessionCode = event.sessionCode.ifBlank { curSession?.sessionCode.orEmpty() },
                            appId = curSession?.appId.orEmpty(),
                            ticketId = event.ticketId,
                            publicId = event.publicId,
                            itemCount = state.items.size
                        )
                    )
                }
                _events.tryEmit(LiveReviewEvent.ShowMessage("Sesión finalizada y lote consolidado"))
            }

            is ReviewStreamEvent.Signal -> handleSignalEvent(event)
        }
    }

    private fun handleSignalEvent(event: ReviewStreamEvent.Signal) {
        val env = event.envelope
        if (env.senderId == localPeerId) return
        if (env.targetId.isNotBlank() && env.targetId != localPeerId) return
        Log.i("RemoteReview", "Signal type=${env.type} from=${env.senderId} target=${env.targetId}")

        val payload = runCatching { JSONObject(env.payloadJson) }.getOrElse { JSONObject() }
        when (env.type) {
            "host_ready" -> {
                hostPeerId = env.senderId
                _uiState.update { it.copy(hostActive = true) }
                announceViewerJoin()
                _events.tryEmit(LiveReviewEvent.ShowMessage("Pantalla compartida en vivo"))
            }

            "host_stop" -> {
                rtcClient.resetPeer()
                _uiState.update { it.copy(hostActive = false) }
                _events.tryEmit(LiveReviewEvent.ShowMessage("La PC detuvo la transmisión"))
            }

            "viewer_join", "viewer_leave" -> {
                if (env.activeViewers >= 0) {
                    _uiState.update { it.copy(activeViewers = env.activeViewers) }
                }
            }

            "offer" -> {
                val sdp = payload.optString("sdp", "")
                if (sdp.isNotBlank()) {
                    hostPeerId = env.senderId
                    _uiState.update { it.copy(hostActive = true) }
                    rtcClient.handleRemoteOffer(sdp, env.senderId, iceServers)
                }
            }

            "ice" -> {
                val cand = payload.optString("candidate", "")
                if (cand.isNotBlank()) {
                    val sdpMid = payload.optString("sdpMid", "").takeIf { it.isNotBlank() && it != "null" }
                    val mLine = payload.optInt("sdpMLineIndex", 0)
                    rtcClient.addRemoteIceCandidate(cand, sdpMid, mLine)
                }
            }

            "inspect_res" -> {
                val reqId = payload.optString("request_id", "")
                if (pendingInspectReqId != null && reqId == pendingInspectReqId) {
                    inspectTimeoutJob?.cancel()
                    pendingInspectReqId = null
                    val found = payload.optBoolean("found", false)
                    val res = RemoteInspectResult(
                        requestId = reqId,
                        found = found,
                        tag = payload.optString("tag", ""),
                        selector = payload.optString("selector", ""),
                        text = payload.optString("text", ""),
                        htmlSnippet = payload.optString("html_snippet", ""),
                        boundsJson = payload.optJSONObject("bounds")?.toString()
                    )
                    _uiState.update {
                        it.copy(
                            isInspectingDom = false,
                            inspectedDom = if (found) res else null
                        )
                    }
                }
            }
        }
    }

    fun announceViewerJoin() {
        if (activeSessionId.isBlank()) return
        viewModelScope.launch {
            val res = repository.sendReviewSessionSignal(
                sessionId = activeSessionId,
                type = "viewer_join",
                senderId = localPeerId
            )
            res.onSuccess { sig ->
                if (sig.iceServers.isNotEmpty()) iceServers = sig.iceServers
                if (sig.hostPeerId.isNotBlank()) hostPeerId = sig.hostPeerId
                _uiState.update {
                    it.copy(
                        hostActive = sig.hostActive,
                        activeViewers = sig.activeViewers
                    )
                }
            }
        }
    }

    fun sendPointerPing(xPct: Float, yPct: Float) {
        if (activeSessionId.isBlank() || !_uiState.value.hostActive) return
        viewModelScope.launch {
            val payload = JSONObject()
                .put("x_pct", xPct.toDouble())
                .put("y_pct", yPct.toDouble())
                .toString()
            repository.sendReviewSessionSignal(
                sessionId = activeSessionId,
                type = "pointer_ping",
                senderId = localPeerId,
                targetId = hostPeerId.takeIf { it.isNotBlank() },
                payloadJson = payload
            )
        }
    }

    fun captureFromLiveStream(renderer: SurfaceViewRenderer?) {
        if (renderer == null || _uiState.value.remoteVideoTrack == null) {
            _events.tryEmit(LiveReviewEvent.ShowMessage("Espera a que la pantalla en vivo cargue para capturar"))
            return
        }
        rtcClient.captureCurrentFrame(renderer) { bitmap ->
            if (bitmap != null) {
                val safeCopy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                _uiState.update {
                    it.copy(
                        capturedBitmap = safeCopy,
                        isAnnotatorOpen = true,
                        inspectedDom = null,
                        isInspectingDom = false
                    )
                }
            } else {
                _events.tryEmit(LiveReviewEvent.ShowMessage("No se pudo congelar el frame actual"))
            }
        }
    }

    fun openAnnotatorWithBitmap(bitmap: Bitmap) {
        _uiState.update {
            it.copy(
                capturedBitmap = bitmap,
                isAnnotatorOpen = true,
                inspectedDom = null,
                isInspectingDom = false
            )
        }
    }

    fun openQuickNoteWithoutScreenshot() {
        _uiState.update {
            it.copy(
                capturedBitmap = null,
                isAnnotatorOpen = true,
                inspectedDom = null,
                isInspectingDom = false
            )
        }
    }

    fun closeAnnotator() {
        inspectTimeoutJob?.cancel()
        pendingInspectReqId = null
        _uiState.update {
            it.copy(
                isAnnotatorOpen = false,
                capturedBitmap = null,
                inspectedDom = null,
                isInspectingDom = false
            )
        }
    }

    fun requestRemoteDomInspect(xPct: Float, yPct: Float) {
        if (!_uiState.value.hostActive || activeSessionId.isBlank()) return
        val reqId = "ins_${UUID.randomUUID().toString().take(8)}"
        pendingInspectReqId = reqId
        _uiState.update { it.copy(isInspectingDom = true) }

        inspectTimeoutJob?.cancel()
        inspectTimeoutJob = viewModelScope.launch {
            val payload = JSONObject()
                .put("request_id", reqId)
                .put("x_pct", xPct.coerceIn(0f, 1f).toDouble())
                .put("y_pct", yPct.coerceIn(0f, 1f).toDouble())
                .toString()

            repository.sendReviewSessionSignal(
                sessionId = activeSessionId,
                type = "inspect_req",
                senderId = localPeerId,
                targetId = hostPeerId.takeIf { it.isNotBlank() },
                payloadJson = payload
            )

            delay(2600L)
            if (pendingInspectReqId == reqId) {
                pendingInspectReqId = null
                _uiState.update { it.copy(isInspectingDom = false) }
            }
        }
    }

    fun submitFinding(
        annotatedBitmap: Bitmap?,
        tag: String,
        selector: String,
        text: String,
        htmlSnippet: String,
        boundsJson: String?,
        note: String,
        severity: ReviewSeverity
    ) {
        if (activeSessionId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingItem = true) }
            val pngBytes = withContext(Dispatchers.Default) {
                annotatedBitmap?.let { bmp ->
                    val scaled = scaleDownIfNeeded(bmp, maxDim = 1440)
                    ByteArrayOutputStream().use { out ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 92, out)
                        out.toByteArray()
                    }
                }
            }

            val res = repository.addReviewSessionItem(
                sessionId = activeSessionId,
                tag = tag.ifBlank { "area" },
                selector = selector,
                text = text,
                htmlSnippet = htmlSnippet,
                note = note.ifBlank { "Hallazgo marcado desde Kinety Mobile" },
                severity = severity,
                boundsJson = boundsJson,
                screenshotPngBytes = pngBytes
            )
            _uiState.update { it.copy(isSubmittingItem = false) }

            res.onSuccess { item ->
                _uiState.update { state ->
                    val exists = state.items.any { it.id == item.id }
                    val updatedThumbs = if (annotatedBitmap != null) {
                        state.itemThumbnails + (item.id to annotatedBitmap)
                    } else {
                        state.itemThumbnails
                    }
                    state.copy(
                        items = if (exists) state.items else state.items + item,
                        itemThumbnails = updatedThumbs,
                        isAnnotatorOpen = false,
                        capturedBitmap = null,
                        inspectedDom = null
                    )
                }
                _events.tryEmit(LiveReviewEvent.ShowMessage("Hallazgo enviado a la sesión en vivo"))
            }.onFailure { err ->
                _events.tryEmit(
                    LiveReviewEvent.ShowMessage(err.message ?: "No se pudo guardar el hallazgo")
                )
            }
        }
    }

    fun removeItem(itemId: String) {
        if (activeSessionId.isBlank()) return
        viewModelScope.launch {
            val res = repository.removeReviewSessionItem(activeSessionId, itemId)
            res.onSuccess {
                _uiState.update { state ->
                    state.copy(items = state.items.filterNot { it.id == itemId })
                }
            }.onFailure { err ->
                _events.tryEmit(LiveReviewEvent.ShowMessage(err.message ?: "Error al eliminar hallazgo"))
            }
        }
    }

    fun finalizeSession() {
        if (activeSessionId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFinalizing = true) }
            val res = repository.finalizeReviewSession(activeSessionId)
            _uiState.update { it.copy(isFinalizing = false) }
            res.onSuccess { fin ->
                rtcClient.resetPeer()
                _uiState.update { state ->
                    state.copy(
                        hostActive = false,
                        session = state.session?.copy(
                            status = "finalized",
                            consolidatedTicketId = fin.ticketId
                        ),
                        finalizeResult = fin
                    )
                }
                _events.tryEmit(LiveReviewEvent.ShowMessage("Lote consolidado creado (${fin.publicId})"))
            }.onFailure { err ->
                _events.tryEmit(LiveReviewEvent.ShowMessage(err.message ?: "No se pudo finalizar la sesión"))
            }
        }
    }

    fun promoteConsolidatedTicket(projectId: String, priority: String) {
        val fin = _uiState.value.finalizeResult
        val session = _uiState.value.session
        val appId = fin?.appId?.takeIf { it.isNotBlank() } ?: session?.appId.orEmpty()
        val ticketId = fin?.ticketId?.takeIf { it.isNotBlank() } ?: session?.consolidatedTicketId.orEmpty()
        if (appId.isBlank() || ticketId.isBlank()) {
            _events.tryEmit(LiveReviewEvent.ShowMessage("Falta el ticket consolidado para promover"))
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isPromoting = true) }
            val res = repository.promoteReviewTicketToIssue(
                appId = appId,
                ticketId = ticketId,
                projectId = projectId,
                priority = priority
            )
            _uiState.update { it.copy(isPromoting = false) }
            res.onSuccess { (issueId, issueCode) ->
                val label = issueCode.ifBlank { "Issue creada" }
                _events.tryEmit(LiveReviewEvent.ShowMessage("Promovido a $label"))
                if (issueId.isNotBlank()) {
                    _events.tryEmit(LiveReviewEvent.OpenIssue(issueId))
                }
            }.onFailure { err ->
                _events.tryEmit(LiveReviewEvent.ShowMessage(err.message ?: "No se pudo promover a Issue"))
            }
        }
    }

    private fun prefetchThumbnails(items: List<ReviewSessionItem>) {
        val sessId = activeSessionId
        if (sessId.isBlank()) return
        items.filter { it.screenshotUrl.isNotBlank() }.forEach { item ->
            if (_uiState.value.itemThumbnails.containsKey(item.id)) return@forEach
            viewModelScope.launch {
                val res = repository.downloadReviewItemScreenshot(sessId, item.id)
                res.onSuccess { bytes ->
                    val bmp = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    if (bmp != null) {
                        _uiState.update { st ->
                            st.copy(itemThumbnails = st.itemThumbnails + (item.id to bmp))
                        }
                    }
                }
            }
        }
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val newW = (src.width * ratio).toInt().coerceAtLeast(1)
        val newH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }

    override fun onCleared() {
        inspectTimeoutJob?.cancel()
        streamJob?.cancel()
        rtcClient.release()
        super.onCleared()
    }
}
