package com.apps.kinety_mobile.ui.screens.review

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.ReviewSessionItem
import com.apps.kinety_mobile.data.model.RtcConnectionState
import androidx.lifecycle.createSavedStateHandle
import com.apps.kinety_mobile.data.remote.RemoteReviewRtcClient
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.AndroidPlatformServices
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetyHeaderIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
actual fun LiveReviewSessionRoute(
    onBack: () -> Unit,
    onOpenIssue: (String) -> Unit
) {
    val viewModel: LiveReviewSessionViewModel = viewModel {
        LiveReviewSessionViewModel(
            savedStateHandle = createSavedStateHandle(),
            repository = KinetyGraph.container.kinetyRepository,
            rtcClientFactory = { onLocalAnswer, onLocalIceCandidate ->
                RemoteReviewRtcClient(
                    context = AndroidPlatformServices.appContext,
                    onLocalAnswer = onLocalAnswer,
                    onLocalIceCandidate = onLocalIceCandidate
                )
            }
        )
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is LiveReviewEvent.ShowMessage -> snackbarHostState.showSnackbar(ev.message)
                is LiveReviewEvent.OpenIssue -> onOpenIssue(ev.issueId)
            }
        }
    }

    LiveReviewSessionScreen(
        uiState = uiState,
        eglBaseContext = viewModel.eglBaseContext,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onReconnect = viewModel::announceViewerJoin,
        onPointerPing = viewModel::sendPointerPing,
        onCaptureFromStream = viewModel::captureFromLiveStream,
        onOpenGalleryBitmap = viewModel::openAnnotatorWithBitmap,
        onOpenQuickNote = viewModel::openQuickNoteWithoutScreenshot,
        onCloseAnnotator = viewModel::closeAnnotator,
        onInspectPoint = viewModel::requestRemoteDomInspect,
        onSubmitFinding = viewModel::submitFinding,
        onRemoveItem = viewModel::removeItem,
        onFinalizeSession = viewModel::finalizeSession,
        onPromoteTicket = viewModel::promoteConsolidatedTicket
    )
}

@Composable
fun LiveReviewSessionScreen(
    uiState: LiveReviewUiState,
    eglBaseContext: EglBase.Context,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onReconnect: () -> Unit,
    onPointerPing: (Float, Float) -> Unit,
    onCaptureFromStream: (SurfaceViewRenderer?) -> Unit,
    onOpenGalleryBitmap: (Bitmap) -> Unit,
    onOpenQuickNote: () -> Unit,
    onCloseAnnotator: () -> Unit,
    onInspectPoint: (Float, Float) -> Unit,
    onSubmitFinding: (
        annotatedBitmap: Bitmap?,
        tag: String,
        selector: String,
        text: String,
        htmlSnippet: String,
        boundsJson: String?,
        note: String,
        severity: com.apps.kinety_mobile.data.model.ReviewSeverity
    ) -> Unit,
    onRemoveItem: (String) -> Unit,
    onFinalizeSession: () -> Unit,
    onPromoteTicket: (projectId: String, priority: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showFinalizeConfirm by remember { mutableStateOf(false) }
    var showPromoteDialog by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    onOpenGalleryBitmap(bmp)
                }
            }
        }
    }

    val session = uiState.session
    val isActive = session?.isActive == true
    val liveGreen = Color(0xFF10B981)

    KinetyBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        KinetyHeaderIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver",
                            onClick = onBack
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = session?.sessionCode ?: "Remote Review",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                LiveStatusPill(
                                    isActive = isActive,
                                    rtcState = uiState.rtcState,
                                    hostActive = uiState.hostActive
                                )
                            }
                            Text(
                                text = session?.title ?: "Cargando sesión...",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isActive) {
                        TextButton(
                            onClick = { showFinalizeConfirm = true },
                            enabled = !uiState.isFinalizing
                        ) {
                            Text(
                                text = "Finalizar",
                                fontWeight = FontWeight.Bold,
                                color = liveGreen,
                                fontSize = 13.sp
                            )
                        }
                    } else if (!session?.consolidatedTicketId.isNullOrBlank()) {
                        TextButton(onClick = { showPromoteDialog = true }) {
                            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Promover", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                if (uiState.isLoading && session == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.error != null && session == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Live WebRTC Viewport Card
                        if (isActive) {
                            item {
                                LiveScreenViewerCard(
                                    eglBaseContext = eglBaseContext,
                                    remoteVideoTrack = uiState.remoteVideoTrack,
                                    hostActive = uiState.hostActive,
                                    rtcState = uiState.rtcState,
                                    isFullscreen = isFullscreen,
                                    onRendererReady = { rendererRef = it },
                                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                                    onReconnect = onReconnect,
                                    onTapPoint = onPointerPing,
                                    onCaptureClick = { onCaptureFromStream(rendererRef) }
                                )
                            }

                            // Action Strip (Capture / Gallery / Quick Note)
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onCaptureFromStream(rendererRef) },
                                        enabled = uiState.remoteVideoTrack != null,
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .height(44.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Capturar", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }

                                    OutlinedButton(
                                        onClick = { galleryPicker.launch("image/*") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Imagen", fontSize = 12.sp)
                                    }

                                    OutlinedButton(
                                        onClick = onOpenQuickNote,
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .height(44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Outlined.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Nota", fontSize = 12.sp)
                                    }
                                }
                            }
                        } else {
                            // Finalized Banner with Promote CTA
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(liveGreen.copy(alpha = 0.12f))
                                        .border(1.dp, liveGreen.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = liveGreen)
                                        Text(
                                            text = "Sesión finalizada · Lote consolidado",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = liveGreen
                                        )
                                    }
                                    Text(
                                        text = "El lote con ${uiState.items.size} hallazgo(s) ya se guardó como ticket consolidado. Puedes promoverlo directamente a una Issue de tu proyecto.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!session?.consolidatedTicketId.isNullOrBlank() || !uiState.finalizeResult?.ticketId.isNullOrBlank()) {
                                        Button(
                                            onClick = { showPromoteDialog = true },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = liveGreen)
                                        ) {
                                            Icon(Icons.Outlined.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Promover lote a Issue", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        // Shared Findings Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "HALLAZGOS EN PARALELO (${uiState.items.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 0.8.sp
                                )
                                if (uiState.activeViewers > 0 && isActive) {
                                    Text(
                                        text = "${uiState.activeViewers} en móvil",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (uiState.items.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                        .padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Todavía no hay hallazgos. Captura la pantalla en vivo o marca un elemento desde la PC para verlos sincronizados aquí.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(uiState.items.reversed(), key = { it.id }) { item ->
                                ReviewFindingCard(
                                    item = item,
                                    thumbnail = uiState.itemThumbnails[item.id],
                                    canDelete = isActive,
                                    onDelete = { onRemoveItem(item.id) },
                                    onPreviewImage = { bmp -> previewBitmap = bmp }
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }

    // Interactive Capture & Annotation Editor
    if (uiState.isAnnotatorOpen) {
        ScreenshotAnnotatorDialog(
            capturedBitmap = uiState.capturedBitmap,
            isHostActive = uiState.hostActive,
            isInspectingDom = uiState.isInspectingDom,
            inspectedDom = uiState.inspectedDom,
            isSubmitting = uiState.isSubmittingItem,
            onInspectPoint = onInspectPoint,
            onDismiss = onCloseAnnotator,
            onSubmit = onSubmitFinding
        )
    }

    // Finalize confirmation
    if (showFinalizeConfirm) {
        AlertDialog(
            onDismissRequest = { showFinalizeConfirm = false },
            title = { Text("Finalizar sesión y generar lote", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Se consolidarán ${uiState.items.size} hallazgo(s) en un ticket de lote en Kinety y luego podrás promoverlo directamente a una Issue.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalizeConfirm = false
                        onFinalizeSession()
                    }
                ) {
                    Text("Finalizar y consolidar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinalizeConfirm = false }) {
                    Text("Seguir revisando")
                }
            }
        )
    }

    // Promote to Issue Dialog
    if (showPromoteDialog) {
        PromoteTicketToIssueDialog(
            sessionCode = session?.sessionCode ?: uiState.finalizeResult?.sessionCode.orEmpty(),
            projects = uiState.projects,
            isPromoting = uiState.isPromoting,
            onDismiss = { if (!uiState.isPromoting) showPromoteDialog = false },
            onConfirm = { projectId, priority ->
                showPromoteDialog = false
                onPromoteTicket(projectId, priority)
            }
        )
    }

    // Fullscreen image preview for existing findings
    previewBitmap?.let { bmp ->
        Dialog(
            onDismissRequest = { previewBitmap = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewBitmap = null },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Captura ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
                IconButton(
                    onClick = { previewBitmap = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cerrar", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun LiveScreenViewerCard(
    eglBaseContext: EglBase.Context,
    remoteVideoTrack: VideoTrack?,
    hostActive: Boolean,
    rtcState: RtcConnectionState,
    isFullscreen: Boolean,
    onRendererReady: (SurfaceViewRenderer?) -> Unit,
    onToggleFullscreen: () -> Unit,
    onReconnect: () -> Unit,
    onTapPoint: (Float, Float) -> Unit,
    onCaptureClick: () -> Unit
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var boundRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(boundRenderer, remoteVideoTrack) {
        val r = boundRenderer
        val t = remoteVideoTrack
        if (r != null && t != null) {
            android.util.Log.i("RemoteReview", "Attaching sink to videoTrack=${t.id()}")
            t.addSink(r)
        }
        onDispose {
            if (r != null && t != null) {
                try {
                    t.removeSink(r)
                } catch (_: Exception) {
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onRendererReady(null)
            try {
                boundRenderer?.release()
            } catch (_: Exception) {
            }
            boundRenderer = null
        }
    }

    val containerModifier = if (isFullscreen) {
        Modifier
            .fillMaxWidth()
            .height(420.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
    }

    Box(
        modifier = containerModifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF020617))
            .border(
                1.dp,
                if (remoteVideoTrack != null) Color(0xFF10B981).copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(16.dp)
            )
            .onSizeChanged { boxSize = it }
            .pointerInput(remoteVideoTrack) {
                detectTapGestures { offset ->
                    if (remoteVideoTrack != null && boxSize.width > 0 && boxSize.height > 0) {
                        onTapPoint(
                            (offset.x / boxSize.width).coerceIn(0f, 1f),
                            (offset.y / boxSize.height).coerceIn(0f, 1f)
                        )
                    }
                }
            }
    ) {
        if (remoteVideoTrack != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(
                            eglBaseContext,
                            object : RendererCommon.RendererEvents {
                                override fun onFirstFrameRendered() {
                                    android.util.Log.i("RemoteReview", "First remote video frame rendered!")
                                }

                                override fun onFrameResolutionChanged(videoWidth: Int, videoHeight: Int, rotation: Int) {
                                    android.util.Log.i("RemoteReview", "Video resolution=${videoWidth}x${videoHeight} rot=$rotation")
                                }
                            }
                        )
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                        setEnableHardwareScaler(true)
                        setMirror(false)
                        boundRenderer = this
                        onRendererReady(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Overlay hint + fullscreen button
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f))
                        .clickable(onClick = onToggleFullscreen)
                        .padding(7.dp)
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = "Pantalla completa",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Toca para señalar en PC · Capturar para anotar",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 10.sp
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onCaptureClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text("Capturar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // Waiting / Connecting placeholder
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tv,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (hostActive) "Conectando pantalla compartida..." else "Esperando transmisión desde la PC",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (hostActive) {
                        rtcState.label
                    } else {
                        "En el widget web de Kinety, pulsa el botón \"Transmitir\" dentro de la Sesión en Vivo."
                    },
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = onReconnect) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Reintentar conexión", color = Color(0xFF38BDF8), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun LiveStatusPill(
    isActive: Boolean,
    rtcState: RtcConnectionState,
    hostActive: Boolean
) {
    val (color, label) = when {
        !isActive -> Color(0xFF94A3B8) to "Finalizada"
        rtcState == RtcConnectionState.CONNECTED -> Color(0xFF10B981) to "En vivo"
        hostActive -> Color(0xFF38BDF8) to "Conectando"
        else -> Color(0xFFF59E0B) to "Sin pantalla"
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun ReviewFindingCard(
    item: ReviewSessionItem,
    thumbnail: Bitmap?,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onPreviewImage: (Bitmap) -> Unit
) {
    val sevColor = severityColor(item.severity)
    val isMobile = item.source.equals("mobile", ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0284C7).copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "<${item.tag}>",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38BDF8)
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (isMobile) Color(0xFF8B5CF6).copy(alpha = 0.18f)
                        else Color(0xFF64748B).copy(alpha = 0.18f)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isMobile) "Móvil" else "Web PC",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isMobile) Color(0xFFC4B5FD) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(sevColor.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = item.severity.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = sevColor
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Eliminar hallazgo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Text(
            text = item.note.ifBlank { "Elemento marcado" },
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (thumbnail != null) {
            val imgBitmap = remember(thumbnail) { thumbnail.asImageBitmap() }
            Image(
                bitmap = imgBitmap,
                contentDescription = "Captura del hallazgo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .clickable { onPreviewImage(thumbnail) }
            )
        }

        if (item.selector.isNotBlank()) {
            Text(
                text = item.selector,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
