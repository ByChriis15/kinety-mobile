package com.apps.kinety_mobile.ui.screens.review

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.Project
import com.apps.kinety_mobile.data.model.ReviewFinalizeResult
import com.apps.kinety_mobile.data.model.ReviewIceServerConfig
import com.apps.kinety_mobile.data.model.ReviewSession
import com.apps.kinety_mobile.data.model.ReviewSessionItem
import com.apps.kinety_mobile.data.model.ReviewSeverity
import com.apps.kinety_mobile.data.model.ReviewStreamEvent
import com.apps.kinety_mobile.data.model.RtcConnectionState
import com.apps.kinety_mobile.data.remote.KinetyHttpException
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.IosRtcEngine
import com.apps.kinety_mobile.platform.IosRtcRegistry
import com.apps.kinety_mobile.platform.json.JSONArray
import com.apps.kinety_mobile.platform.json.JSONObject
import com.apps.kinety_mobile.platform.randomUuid
import com.apps.kinety_mobile.platform.ui.rememberFilePicker
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyHeaderIconButton
import com.apps.kinety_mobile.ui.theme.KinetyMono
import kotlinx.cinterop.ExperimentalForeignApi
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
import org.jetbrains.skia.Image as SkiaImage

private data class IosLiveReviewUiState(
    val isLoading: Boolean = true,
    val session: ReviewSession? = null,
    val items: List<ReviewSessionItem> = emptyList(),
    val hostActive: Boolean = false,
    val activeViewers: Int = 0,
    val rtcState: RtcConnectionState = RtcConnectionState.WAITING_HOST,
    val hasVideoTrack: Boolean = false,
    val capturedPngBytes: ByteArray? = null,
    val isFindingDialogOpen: Boolean = false,
    val isSubmittingItem: Boolean = false,
    val isFinalizing: Boolean = false,
    val finalizeResult: ReviewFinalizeResult? = null,
    val isPromoting: Boolean = false,
    val projects: List<Project> = emptyList(),
    val error: String? = null
)

private sealed interface IosLiveReviewEvent {
    data class ShowMessage(val message: String) : IosLiveReviewEvent
    data class OpenIssue(val issueId: String) : IosLiveReviewEvent
}

private class IosLiveReviewSessionViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: KinetyRepository
) : ViewModel() {

    private val sessionIdArg: String = savedStateHandle.get<String>("sessionId").orEmpty()
    private val localPeerId: String = "ios_${randomUuid().replace("-", "").take(10)}"

    private var activeSessionId: String = sessionIdArg
    private var hostPeerId: String = ""
    private var iceServers: List<ReviewIceServerConfig> = listOf(
        ReviewIceServerConfig(urls = listOf("stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302"))
    )
    private var streamJob: Job? = null

    private val _uiState = MutableStateFlow(IosLiveReviewUiState())
    val uiState: StateFlow<IosLiveReviewUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<IosLiveReviewEvent>(extraBufferCapacity = 6)
    val events: SharedFlow<IosLiveReviewEvent> = _events.asSharedFlow()

    val rtcEngine: IosRtcEngine? = IosRtcRegistry.factory?.create(
        onStateChange = { raw ->
            val mapped = when (raw.uppercase()) {
                "CONNECTING" -> RtcConnectionState.CONNECTING
                "CONNECTED" -> RtcConnectionState.CONNECTED
                "FAILED" -> RtcConnectionState.FAILED
                "DISCONNECTED" -> RtcConnectionState.DISCONNECTED
                else -> RtcConnectionState.WAITING_HOST
            }
            _uiState.update { it.copy(rtcState = mapped) }
        },
        onHasVideoTrack = { hasVideo ->
            _uiState.update { it.copy(hasVideoTrack = hasVideo) }
        },
        onLocalAnswer = { sdp, targetHostId ->
            viewModelScope.launch {
                val payload = JSONObject().put("type", "answer").put("sdp", sdp).toString()
                repository.sendReviewSessionSignal(
                    sessionId = activeSessionId,
                    type = "answer",
                    senderId = localPeerId,
                    targetId = targetHostId,
                    payloadJson = payload
                )
            }
        },
        onLocalIceCandidate = { candidate, sdpMid, sdpMLineIndex, targetHostId ->
            viewModelScope.launch {
                val payload = JSONObject().apply {
                    put("candidate", candidate)
                    if (sdpMid != null) put("sdpMid", sdpMid)
                    put("sdpMLineIndex", sdpMLineIndex)
                }.toString()
                repository.sendReviewSessionSignal(
                    sessionId = activeSessionId,
                    type = "ice",
                    senderId = localPeerId,
                    targetId = targetHostId,
                    payloadJson = payload
                )
            }
        }
    )

    init {
        viewModelScope.launch {
            repository.projectsFlow.collect { projs ->
                _uiState.update { it.copy(projects = projs) }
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
                        _events.tryEmit(IosLiveReviewEvent.ShowMessage(httpErr.message ?: "Conexión cerrada"))
                        break
                    }
                } catch (_: Exception) {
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
                if (event.iceServers.isNotEmpty()) iceServers = event.iceServers
                if (event.hostPeerId.isNotBlank()) hostPeerId = event.hostPeerId
                _uiState.update {
                    it.copy(hostActive = event.hostActive, activeViewers = event.activeViewers)
                }
                announceViewerJoin()
            }
            is ReviewStreamEvent.ItemAdded -> {
                _uiState.update { st ->
                    if (st.items.any { it.id == event.item.id }) st
                    else st.copy(items = st.items + event.item)
                }
            }
            is ReviewStreamEvent.ItemRemoved -> {
                _uiState.update { st ->
                    st.copy(items = st.items.filterNot { it.id == event.itemId })
                }
            }
            is ReviewStreamEvent.SessionFinalized -> {
                rtcEngine?.resetPeer()
                val cur = _uiState.value.session
                _uiState.update { st ->
                    st.copy(
                        hostActive = false,
                        session = st.session?.copy(
                            status = "finalized",
                            consolidatedTicketId = event.ticketId.ifBlank { st.session.consolidatedTicketId }
                        ),
                        finalizeResult = st.finalizeResult ?: ReviewFinalizeResult(
                            sessionId = activeSessionId,
                            sessionCode = event.sessionCode.ifBlank { cur?.sessionCode.orEmpty() },
                            appId = cur?.appId.orEmpty(),
                            ticketId = event.ticketId,
                            publicId = event.publicId,
                            itemCount = st.items.size
                        )
                    )
                }
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("Sesión finalizada y lote consolidado"))
            }
            is ReviewStreamEvent.Signal -> handleSignalEvent(event)
        }
    }

    private fun handleSignalEvent(event: ReviewStreamEvent.Signal) {
        val env = event.envelope
        if (env.senderId == localPeerId) return
        if (env.targetId.isNotBlank() && env.targetId != localPeerId) return
        val payload = runCatching { JSONObject(env.payloadJson) }.getOrElse { JSONObject() }

        when (env.type) {
            "host_ready" -> {
                hostPeerId = env.senderId
                _uiState.update { it.copy(hostActive = true) }
                announceViewerJoin()
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("Pantalla compartida en vivo"))
            }
            "host_stop" -> {
                rtcEngine?.resetPeer()
                _uiState.update { it.copy(hostActive = false) }
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("La PC detuvo la transmisión"))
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
                    rtcEngine?.handleRemoteOffer(sdp, env.senderId, serializeIceServers(iceServers))
                }
            }
            "ice" -> {
                val cand = payload.optString("candidate", "")
                if (cand.isNotBlank()) {
                    val sdpMid = payload.optString("sdpMid", "").takeIf { it.isNotBlank() && it != "null" }
                    val mLine = payload.optInt("sdpMLineIndex", 0)
                    rtcEngine?.addRemoteIceCandidate(cand, sdpMid, mLine)
                }
            }
        }
    }

    private fun serializeIceServers(servers: List<ReviewIceServerConfig>): String {
        val arr = JSONArray()
        servers.forEach { cfg ->
            val urls = JSONArray()
            cfg.urls.forEach { urls.put(it) }
            val obj = JSONObject().apply {
                put("urls", urls)
                if (!cfg.username.isNullOrBlank()) put("username", cfg.username)
                if (!cfg.credential.isNullOrBlank()) put("credential", cfg.credential)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun announceViewerJoin() {
        val sid = activeSessionId.ifBlank { return }
        viewModelScope.launch {
            repository.sendReviewSessionSignal(
                sessionId = sid,
                type = "viewer_join",
                senderId = localPeerId,
                targetId = hostPeerId.takeIf { it.isNotBlank() },
                payloadJson = JSONObject().put("platform", "ios").toString()
            )
        }
    }

    fun sendPointerPing(xRatio: Float, yRatio: Float) {
        val sid = activeSessionId.ifBlank { return }
        viewModelScope.launch {
            val payload = JSONObject()
                .put("x", xRatio.coerceIn(0f, 1f).toDouble())
                .put("y", yRatio.coerceIn(0f, 1f).toDouble())
                .toString()
            repository.sendReviewSessionSignal(
                sessionId = sid,
                type = "pointer_ping",
                senderId = localPeerId,
                targetId = hostPeerId.takeIf { it.isNotBlank() },
                payloadJson = payload
            )
        }
    }

    fun captureFromLiveStream() {
        val engine = rtcEngine
        if (engine == null) {
            _events.tryEmit(IosLiveReviewEvent.ShowMessage("Motor WebRTC no disponible en este build"))
            return
        }
        engine.captureCurrentFramePng { bytes ->
            if (bytes != null && bytes.isNotEmpty()) {
                _uiState.update { it.copy(capturedPngBytes = bytes, isFindingDialogOpen = true) }
            } else {
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("Aún no llega un fotograma de video; puedes adjuntar una captura desde Fotos."))
            }
        }
    }

    fun openFindingWithBytes(bytes: ByteArray?) {
        _uiState.update { it.copy(capturedPngBytes = bytes, isFindingDialogOpen = true) }
    }

    fun closeFindingDialog() {
        _uiState.update { it.copy(capturedPngBytes = null, isFindingDialogOpen = false) }
    }

    fun submitFinding(note: String, severity: ReviewSeverity) {
        val sid = activeSessionId.ifBlank { return }
        val cleanNote = note.trim()
        if (cleanNote.isBlank()) return
        val screenshot = _uiState.value.capturedPngBytes
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingItem = true) }
            val res = repository.addReviewSessionItem(
                sessionId = sid,
                tag = "ios_review",
                selector = "",
                text = cleanNote.take(80),
                htmlSnippet = "",
                note = cleanNote,
                severity = severity,
                boundsJson = null,
                screenshotPngBytes = screenshot
            )
            _uiState.update { it.copy(isSubmittingItem = false) }
            res.onSuccess { item ->
                _uiState.update { st ->
                    st.copy(
                        items = if (st.items.any { it.id == item.id }) st.items else st.items + item,
                        capturedPngBytes = null,
                        isFindingDialogOpen = false
                    )
                }
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("Hallazgo agregado"))
            }.onFailure { err ->
                _events.tryEmit(IosLiveReviewEvent.ShowMessage(err.message ?: "No se pudo guardar el hallazgo"))
            }
        }
    }

    fun deleteItem(itemId: String) {
        val sid = activeSessionId.ifBlank { return }
        viewModelScope.launch {
            repository.removeReviewSessionItem(sid, itemId).onSuccess {
                _uiState.update { st -> st.copy(items = st.items.filterNot { it.id == itemId }) }
            }.onFailure { err ->
                _events.tryEmit(IosLiveReviewEvent.ShowMessage(err.message ?: "No se pudo eliminar"))
            }
        }
    }

    fun finalizeSession() {
        val sid = activeSessionId.ifBlank { return }
        viewModelScope.launch {
            _uiState.update { it.copy(isFinalizing = true) }
            val res = repository.finalizeReviewSession(sid)
            _uiState.update { it.copy(isFinalizing = false) }
            res.onSuccess { result ->
                rtcEngine?.resetPeer()
                _uiState.update { st ->
                    st.copy(
                        hostActive = false,
                        session = st.session?.copy(status = "finalized", consolidatedTicketId = result.ticketId),
                        finalizeResult = result
                    )
                }
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("Sesión finalizada (${result.publicId})"))
            }.onFailure { err ->
                _events.tryEmit(IosLiveReviewEvent.ShowMessage(err.message ?: "No se pudo finalizar"))
            }
        }
    }

    fun promoteToIssue(projectId: String) {
        val session = _uiState.value.session ?: return
        val ticketId = _uiState.value.finalizeResult?.ticketId
            ?: session.consolidatedTicketId.orEmpty()
        if (ticketId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPromoting = true) }
            val res = repository.promoteReviewTicketToIssue(session.appId, ticketId, projectId)
            _uiState.update { it.copy(isPromoting = false) }
            res.onSuccess { (issueId, code) ->
                _events.tryEmit(IosLiveReviewEvent.ShowMessage("Promovido a $code"))
                _events.tryEmit(IosLiveReviewEvent.OpenIssue(issueId))
            }.onFailure { err ->
                _events.tryEmit(IosLiveReviewEvent.ShowMessage(err.message ?: "No se pudo promover"))
            }
        }
    }

    override fun onCleared() {
        streamJob?.cancel()
        rtcEngine?.dispose()
        super.onCleared()
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun LiveReviewSessionRoute(
    onBack: () -> Unit,
    onOpenIssue: (String) -> Unit
) {
    val viewModel: IosLiveReviewSessionViewModel = viewModel {
        IosLiveReviewSessionViewModel(
            savedStateHandle = createSavedStateHandle(),
            repository = KinetyGraph.container.kinetyRepository
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPromoteDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberFilePicker(imagesOnly = true) { picked ->
        if (picked != null) {
            viewModel.openFindingWithBytes(picked.bytes)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is IosLiveReviewEvent.ShowMessage -> snackbarHostState.showSnackbar(ev.message)
                is IosLiveReviewEvent.OpenIssue -> onOpenIssue(ev.issueId)
            }
        }
    }

    KinetyBackdrop {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = padding.calculateBottomPadding())
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        KinetyHeaderIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver",
                            onClick = onBack
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.session?.title?.ifBlank { "Revisión en vivo" } ?: "Revisión en vivo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${uiState.session?.sessionCode.orEmpty()} · ${rtcStateLabel(uiState.rtcState)}",
                                fontFamily = KinetyMono,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    KinetyHeaderIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Reconectar",
                        onClick = viewModel::announceViewerJoin
                    )
                }

                if (uiState.isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.error != null && uiState.session == null) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(uiState.error ?: "Error", color = MaterialTheme.colorScheme.error)
                            Button(onClick = viewModel::loadSessionAndConnect) { Text("Reintentar") }
                        }
                    }
                } else {
                    // Live WebRTC Video Container
                    var videoSize by remember { mutableStateOf(IntSize.Zero) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .onSizeChanged { videoSize = it }
                            .pointerInput(uiState.hasVideoTrack) {
                                detectTapGestures { offset ->
                                    if (videoSize.width > 0 && videoSize.height > 0) {
                                        viewModel.sendPointerPing(
                                            offset.x / videoSize.width.toFloat(),
                                            offset.y / videoSize.height.toFloat()
                                        )
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val engine = viewModel.rtcEngine
                        if (engine != null) {
                            UIKitView(
                                factory = { engine.createVideoView() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (!uiState.hasVideoTrack) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tv,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = if (uiState.hostActive) "Conectando pantalla compartida…" else "Esperando transmisión desde la PC…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Action bar: Capture / Photo / Quick note / Finalize
                    if (uiState.session?.isActive == true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = viewModel::captureFromLiveStream,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Capturar", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = photoPicker,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = "Fotos", modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = { viewModel.openFindingWithBytes(null) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.AddComment, contentDescription = "Nota", modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = viewModel::finalizeSession,
                                enabled = !uiState.isFinalizing && uiState.items.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = "Finalizar", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else if (uiState.projects.isNotEmpty() && !uiState.session?.consolidatedTicketId.isNullOrBlank()) {
                        Button(
                            onClick = { showPromoteDialog = true },
                            enabled = !uiState.isPromoting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Promover hallazgos a Issue")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Findings list
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(items = uiState.items, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = item.note.ifBlank { item.text.ifBlank { "Hallazgo" } },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.severity.label.uppercase(),
                                        fontFamily = KinetyMono,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (uiState.session?.isActive == true) {
                                    IconButton(onClick = { viewModel.deleteItem(item.id) }) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "Eliminar",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.isFindingDialogOpen) {
        IosFindingDialog(
            pngBytes = uiState.capturedPngBytes,
            isSubmitting = uiState.isSubmittingItem,
            onDismiss = viewModel::closeFindingDialog,
            onSubmit = viewModel::submitFinding
        )
    }

    if (showPromoteDialog) {
        AlertDialog(
            onDismissRequest = { showPromoteDialog = false },
            title = { Text("Elegir proyecto destino") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.projects.forEach { proj ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    showPromoteDialog = false
                                    viewModel.promoteToIssue(proj.id)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("${proj.name} (${proj.key})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPromoteDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun IosFindingDialog(
    pngBytes: ByteArray?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, ReviewSeverity) -> Unit
) {
    var note by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(ReviewSeverity.MEDIUM) }
    val preview: ImageBitmap? = remember(pngBytes) {
        pngBytes?.let { runCatching { SkiaImage.makeFromEncoded(it).toComposeImageBitmap() }.getOrNull() }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Nuevo hallazgo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        contentDescription = "Captura",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Descripción del hallazgo") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReviewSeverity.entries.forEach { sev ->
                        val selected = severity == sev
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { severity = sev }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(sev.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(note, severity) },
                enabled = note.isNotBlank() && !isSubmitting
            ) {
                Text(if (isSubmitting) "Guardando…" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
        }
    )
}

private fun rtcStateLabel(state: RtcConnectionState): String = when (state) {
    RtcConnectionState.IDLE -> "En espera"
    RtcConnectionState.WAITING_HOST -> "Esperando host"
    RtcConnectionState.CONNECTING -> "Conectando…"
    RtcConnectionState.CONNECTED -> "En vivo"
    RtcConnectionState.DISCONNECTED -> "Desconectado"
    RtcConnectionState.FAILED -> "Error de conexión"
}
