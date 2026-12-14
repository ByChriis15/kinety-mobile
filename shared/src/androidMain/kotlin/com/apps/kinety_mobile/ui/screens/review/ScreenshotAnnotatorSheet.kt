package com.apps.kinety_mobile.ui.screens.review

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apps.kinety_mobile.data.model.RemoteInspectResult
import com.apps.kinety_mobile.data.model.ReviewSeverity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class AnnotatorTool(val label: String, val icon: ImageVector) {
    BOX("Recuadro", Icons.Outlined.CropSquare),
    PIN("Pin", Icons.Outlined.MyLocation),
    ARROW("Flecha", Icons.Outlined.NorthEast),
    DRAW("Trazo", Icons.Outlined.Brush)
}

/** Normalized 0..1 coordinates so annotations render crisply at original bitmap resolution. */
sealed interface NormalizedAnnotation {
    val colorInt: Int

    data class BoxRect(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        override val colorInt: Int
    ) : NormalizedAnnotation

    data class Pin(
        val x: Float,
        val y: Float,
        val number: Int,
        override val colorInt: Int
    ) : NormalizedAnnotation

    data class Arrow(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        override val colorInt: Int
    ) : NormalizedAnnotation

    data class Freehand(
        val points: List<Pair<Float, Float>>,
        override val colorInt: Int
    ) : NormalizedAnnotation
}

@Composable
fun ScreenshotAnnotatorDialog(
    capturedBitmap: Bitmap?,
    isHostActive: Boolean,
    isInspectingDom: Boolean,
    inspectedDom: RemoteInspectResult?,
    isSubmitting: Boolean,
    onInspectPoint: (xPct: Float, yPct: Float) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        annotatedBitmap: Bitmap?,
        tag: String,
        selector: String,
        text: String,
        htmlSnippet: String,
        boundsJson: String?,
        note: String,
        severity: ReviewSeverity
    ) -> Unit
) {
    var selectedTool by remember { mutableStateOf(AnnotatorTool.BOX) }
    var selectedColorInt by remember { mutableStateOf(AndroidColor.parseColor("#EF4444")) }
    val annotations = remember { mutableStateListOf<NormalizedAnnotation>() }
    var activeDraft by remember { mutableStateOf<NormalizedAnnotation?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    var note by remember { mutableStateOf("") }
    var manualTag by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(ReviewSeverity.MEDIUM) }

    LaunchedEffect(inspectedDom) {
        if (inspectedDom != null && inspectedDom.found && inspectedDom.tag.isNotBlank()) {
            manualTag = inspectedDom.tag
        }
    }

    val palette = remember {
        listOf(
            AndroidColor.parseColor("#EF4444"), // Red
            AndroidColor.parseColor("#38BDF8"), // Sky Cyan
            AndroidColor.parseColor("#F59E0B"), // Amber
            AndroidColor.parseColor("#10B981")  // Emerald
        )
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                        }
                        Column {
                            Text(
                                text = if (capturedBitmap != null) "Marcar hallazgo en captura" else "Nuevo hallazgo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (capturedBitmap != null) {
                                    "Señala la sección afectada y escribe qué corregir"
                                } else {
                                    "Se sincronizará en vivo con la sesión"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (capturedBitmap != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = {
                                    if (annotations.isNotEmpty()) annotations.removeAt(annotations.lastIndex)
                                },
                                enabled = annotations.isNotEmpty() && !isSubmitting
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Deshacer")
                            }
                            IconButton(
                                onClick = { annotations.clear() },
                                enabled = annotations.isNotEmpty() && !isSubmitting
                            ) {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = "Limpiar")
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (capturedBitmap != null) {
                        // Tool bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AnnotatorTool.entries.forEach { tool ->
                                    val active = selectedTool == tool
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .border(
                                                1.dp,
                                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable { selectedTool = tool }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = tool.icon,
                                                contentDescription = tool.label,
                                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = tool.label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                palette.forEach { colorInt ->
                                    val selected = selectedColorInt == colorInt
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(colorInt))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) Color.White else Color.Black.copy(alpha = 0.3f),
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColorInt = colorInt }
                                    )
                                }
                            }
                        }

                        // Interactive Canvas over captured bitmap
                        val aspect = (capturedBitmap.width.toFloat() / capturedBitmap.height.coerceAtLeast(1).toFloat())
                            .coerceIn(0.6f, 2.2f)
                        val imageBitmap = remember(capturedBitmap) { capturedBitmap.asImageBitmap() }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF020617))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(selectedTool, selectedColorInt, isHostActive) {
                                    detectTapGestures { offset ->
                                        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@detectTapGestures
                                        val nx = (offset.x / canvasSize.width).coerceIn(0f, 1f)
                                        val ny = (offset.y / canvasSize.height).coerceIn(0f, 1f)
                                        val pinNumber = annotations.count { it is NormalizedAnnotation.Pin } + 1
                                        annotations.add(
                                            NormalizedAnnotation.Pin(
                                                x = nx,
                                                y = ny,
                                                number = pinNumber,
                                                colorInt = selectedColorInt
                                            )
                                        )
                                        if (isHostActive) {
                                            onInspectPoint(nx, ny)
                                        }
                                    }
                                }
                                .pointerInput(selectedTool, selectedColorInt, isHostActive) {
                                    var startNorm = 0f to 0f
                                    var freePoints = mutableListOf<Pair<Float, Float>>()
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            if (canvasSize.width <= 0 || canvasSize.height <= 0) return@detectDragGestures
                                            val nx = (offset.x / canvasSize.width).coerceIn(0f, 1f)
                                            val ny = (offset.y / canvasSize.height).coerceIn(0f, 1f)
                                            startNorm = nx to ny
                                            when (selectedTool) {
                                                AnnotatorTool.BOX -> {
                                                    activeDraft = NormalizedAnnotation.BoxRect(nx, ny, nx, ny, selectedColorInt)
                                                }
                                                AnnotatorTool.ARROW -> {
                                                    activeDraft = NormalizedAnnotation.Arrow(nx, ny, nx, ny, selectedColorInt)
                                                }
                                                AnnotatorTool.DRAW -> {
                                                    freePoints = mutableListOf(nx to ny)
                                                    activeDraft = NormalizedAnnotation.Freehand(freePoints.toList(), selectedColorInt)
                                                }
                                                AnnotatorTool.PIN -> {
                                                    val num = annotations.count { it is NormalizedAnnotation.Pin } + 1
                                                    activeDraft = NormalizedAnnotation.Pin(nx, ny, num, selectedColorInt)
                                                }
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            if (canvasSize.width <= 0 || canvasSize.height <= 0) return@detectDragGestures
                                            change.consume()
                                            val nx = (change.position.x / canvasSize.width).coerceIn(0f, 1f)
                                            val ny = (change.position.y / canvasSize.height).coerceIn(0f, 1f)
                                            when (selectedTool) {
                                                AnnotatorTool.BOX -> {
                                                    activeDraft = NormalizedAnnotation.BoxRect(
                                                        startNorm.first, startNorm.second, nx, ny, selectedColorInt
                                                    )
                                                }
                                                AnnotatorTool.ARROW -> {
                                                    activeDraft = NormalizedAnnotation.Arrow(
                                                        startNorm.first, startNorm.second, nx, ny, selectedColorInt
                                                    )
                                                }
                                                AnnotatorTool.DRAW -> {
                                                    freePoints.add(nx to ny)
                                                    activeDraft = NormalizedAnnotation.Freehand(freePoints.toList(), selectedColorInt)
                                                }
                                                AnnotatorTool.PIN -> {
                                                    val num = annotations.count { it is NormalizedAnnotation.Pin } + 1
                                                    activeDraft = NormalizedAnnotation.Pin(nx, ny, num, selectedColorInt)
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            val committed = activeDraft
                                            activeDraft = null
                                            if (committed != null) {
                                                annotations.add(committed)
                                                if (isHostActive) {
                                                    val (ix, iy) = when (committed) {
                                                        is NormalizedAnnotation.BoxRect ->
                                                            ((committed.x1 + committed.x2) / 2f) to ((committed.y1 + committed.y2) / 2f)
                                                        is NormalizedAnnotation.Arrow -> committed.x2 to committed.y2
                                                        is NormalizedAnnotation.Pin -> committed.x to committed.y
                                                        is NormalizedAnnotation.Freehand -> committed.points.firstOrNull() ?: (0.5f to 0.5f)
                                                    }
                                                    onInspectPoint(ix, iy)
                                                }
                                            }
                                        },
                                        onDragCancel = { activeDraft = null }
                                    )
                                }
                        ) {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = "Captura congelada",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val all = if (activeDraft != null) annotations + activeDraft!! else annotations
                                all.forEach { ann ->
                                    drawAnnotationOnComposeCanvas(ann)
                                }
                            }
                        }
                    }

                    // Detected DOM Element Banner (from PC elementFromPoint)
                    if (isInspectingDom || inspectedDom != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0EA5E9).copy(alpha = 0.12f))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isInspectingDom) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF38BDF8)
                                )
                                Text(
                                    text = "Detectando etiqueta HTML en la PC...",
                                    fontSize = 12.sp,
                                    color = Color(0xFF38BDF8),
                                    fontWeight = FontWeight.Medium
                                )
                            } else if (inspectedDom != null && inspectedDom.found) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF0284C7))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "<${inspectedDom.tag}>",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = inspectedDom.selector.ifBlank { "Elemento detectado en PC" },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (inspectedDom.text.isNotBlank()) {
                                        Text(
                                            text = "\"${inspectedDom.text}\"",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tag / Section field
                    OutlinedTextField(
                        value = manualTag,
                        onValueChange = { manualTag = it },
                        label = { Text("Etiqueta / Sección (ej. button, navbar, checkout)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Note field
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("¿Qué error ocurrió o qué se debe corregir?") },
                        placeholder = { Text("Ej. Al hacer clic el modal se corta en pantallas pequeñas...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Severity selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Severidad",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReviewSeverity.entries.forEach { sev ->
                                val selected = severity == sev
                                val sevColor = severityColor(sev)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) sevColor.copy(alpha = 0.2f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) sevColor else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { severity = sev }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = sev.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) sevColor else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Bottom submit CTA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val burned = capturedBitmap?.let { bmp ->
                                burnAnnotationsIntoBitmap(bmp, annotations.toList())
                            }
                            onSubmit(
                                burned,
                                manualTag.trim().ifBlank { inspectedDom?.tag.orEmpty().ifBlank { "area" } },
                                inspectedDom?.selector.orEmpty(),
                                inspectedDom?.text.orEmpty(),
                                inspectedDom?.htmlSnippet.orEmpty(),
                                inspectedDom?.boundsJson,
                                note.trim().ifBlank { "Hallazgo marcado durante Remote Review" },
                                severity
                            )
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enviando a sesión...")
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enviar hallazgo en vivo", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAnnotationOnComposeCanvas(
    ann: NormalizedAnnotation
) {
    val w = size.width
    val h = size.height
    val color = Color(ann.colorInt)
    val strokePx = max(4f, w * 0.008f)

    when (ann) {
        is NormalizedAnnotation.BoxRect -> {
            val left = min(ann.x1, ann.x2) * w
            val top = min(ann.y1, ann.y2) * h
            val rectW = kotlin.math.abs(ann.x2 - ann.x1) * w
            val rectH = kotlin.math.abs(ann.y2 - ann.y1) * h
            drawRect(
                color = color.copy(alpha = 0.14f),
                topLeft = Offset(left, top),
                size = Size(rectW, rectH)
            )
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                style = Stroke(width = strokePx)
            )
        }

        is NormalizedAnnotation.Pin -> {
            val cx = ann.x * w
            val cy = ann.y * h
            val r = max(14f, w * 0.025f)
            drawCircle(color = color.copy(alpha = 0.28f), radius = r * 1.45f, center = Offset(cx, cy))
            drawCircle(color = color, radius = r, center = Offset(cx, cy))
            drawCircle(color = Color.White, radius = r * 0.42f, center = Offset(cx, cy))
        }

        is NormalizedAnnotation.Arrow -> {
            val start = Offset(ann.x1 * w, ann.y1 * h)
            val end = Offset(ann.x2 * w, ann.y2 * h)
            drawLine(color = color, start = start, end = end, strokeWidth = strokePx, cap = StrokeCap.Round)
            val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
            val headLen = max(18f, w * 0.04f)
            val wing1 = Offset(
                (end.x - headLen * cos(angle - Math.PI / 6)).toFloat(),
                (end.y - headLen * sin(angle - Math.PI / 6)).toFloat()
            )
            val wing2 = Offset(
                (end.x - headLen * cos(angle + Math.PI / 6)).toFloat(),
                (end.y - headLen * sin(angle + Math.PI / 6)).toFloat()
            )
            drawLine(color = color, start = end, end = wing1, strokeWidth = strokePx, cap = StrokeCap.Round)
            drawLine(color = color, start = end, end = wing2, strokeWidth = strokePx, cap = StrokeCap.Round)
        }

        is NormalizedAnnotation.Freehand -> {
            if (ann.points.size >= 2) {
                val path = Path().apply {
                    val first = ann.points.first()
                    moveTo(first.first * w, first.second * h)
                    for (i in 1 until ann.points.size) {
                        lineTo(ann.points[i].first * w, ann.points[i].second * h)
                    }
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

fun burnAnnotationsIntoBitmap(
    source: Bitmap,
    annotations: List<NormalizedAnnotation>
): Bitmap {
    val result = source.copy(Bitmap.Config.ARGB_8888, true)
    if (annotations.isEmpty()) return result

    val canvas = AndroidCanvas(result)
    val w = result.width.toFloat()
    val h = result.height.toFloat()
    val strokePx = max(5f, w * 0.006f)

    annotations.forEach { ann ->
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ann.colorInt
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ann.colorInt
            style = Paint.Style.FILL
        }

        when (ann) {
            is NormalizedAnnotation.BoxRect -> {
                val rect = RectF(
                    min(ann.x1, ann.x2) * w,
                    min(ann.y1, ann.y2) * h,
                    max(ann.x1, ann.x2) * w,
                    max(ann.y1, ann.y2) * h
                )
                val tintPaint = Paint(fillPaint).apply { alpha = 40 }
                canvas.drawRect(rect, tintPaint)
                canvas.drawRect(rect, strokePaint)
            }

            is NormalizedAnnotation.Pin -> {
                val cx = ann.x * w
                val cy = ann.y * h
                val r = max(18f, w * 0.022f)
                val halo = Paint(fillPaint).apply { alpha = 75 }
                canvas.drawCircle(cx, cy, r * 1.4f, halo)
                canvas.drawCircle(cx, cy, r, fillPaint)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.WHITE
                    textSize = r * 1.15f
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                }
                val fm = textPaint.fontMetrics
                val baseline = cy - (fm.ascent + fm.descent) / 2f
                canvas.drawText(ann.number.toString(), cx, baseline, textPaint)
            }

            is NormalizedAnnotation.Arrow -> {
                val x1 = ann.x1 * w
                val y1 = ann.y1 * h
                val x2 = ann.x2 * w
                val y2 = ann.y2 * h
                canvas.drawLine(x1, y1, x2, y2, strokePaint)
                val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                val headLen = max(24f, w * 0.035f)
                canvas.drawLine(
                    x2, y2,
                    (x2 - headLen * cos(angle - Math.PI / 6)).toFloat(),
                    (y2 - headLen * sin(angle - Math.PI / 6)).toFloat(),
                    strokePaint
                )
                canvas.drawLine(
                    x2, y2,
                    (x2 - headLen * cos(angle + Math.PI / 6)).toFloat(),
                    (y2 - headLen * sin(angle + Math.PI / 6)).toFloat(),
                    strokePaint
                )
            }

            is NormalizedAnnotation.Freehand -> {
                if (ann.points.size >= 2) {
                    val path = AndroidPath().apply {
                        val first = ann.points.first()
                        moveTo(first.first * w, first.second * h)
                        for (i in 1 until ann.points.size) {
                            lineTo(ann.points[i].first * w, ann.points[i].second * h)
                        }
                    }
                    canvas.drawPath(path, strokePaint)
                }
            }
        }
    }

    return result
}

fun severityColor(sev: ReviewSeverity): Color = when (sev) {
    ReviewSeverity.LOW -> Color(0xFF10B981)
    ReviewSeverity.MEDIUM -> Color(0xFF38BDF8)
    ReviewSeverity.HIGH -> Color(0xFFF97316)
    ReviewSeverity.CRITICAL -> Color(0xFFEF4444)
}
