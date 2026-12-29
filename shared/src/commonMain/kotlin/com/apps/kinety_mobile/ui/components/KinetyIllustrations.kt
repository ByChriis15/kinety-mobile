package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ilustraciones de línea para vacíos y errores, con el mismo trazo y paleta del zorro:
 * líneas en el color del texto secundario y un acento en el color principal.
 */
enum class KinetyIllustration { EmptyList, InboxZero, NoResults, Offline, Error, Done, Projects }

@Composable
fun KinetyIllustrationArt(
    kind: KinetyIllustration,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp
) {
    val line = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val soft = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 100f
        val stroke = Stroke(width = 2.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Halo suave común a todas las piezas.
        drawCircle(soft, radius = 44f * s, center = center)
        when (kind) {
            KinetyIllustration.EmptyList -> emptyList(s, line, accent, stroke)
            KinetyIllustration.InboxZero -> inboxZero(s, line, accent, stroke)
            KinetyIllustration.NoResults -> noResults(s, line, accent, stroke)
            KinetyIllustration.Offline -> offline(s, line, accent, stroke)
            KinetyIllustration.Error -> error(s, line, accent, stroke)
            KinetyIllustration.Done -> done(s, line, accent, stroke)
            KinetyIllustration.Projects -> projects(s, line, accent, stroke)
        }
    }
}

private fun DrawScope.card(s: Float, x: Float, y: Float, w: Float, h: Float, color: Color, stroke: Stroke) =
    drawRoundRect(color, Offset(x * s, y * s), Size(w * s, h * s), CornerRadius(6f * s), style = stroke)

private fun DrawScope.bar(s: Float, x: Float, y: Float, w: Float, color: Color, stroke: Stroke) =
    drawLine(color, Offset(x * s, y * s), Offset((x + w) * s, y * s), stroke.width, StrokeCap.Round)

private fun DrawScope.emptyList(s: Float, line: Color, accent: Color, stroke: Stroke) {
    card(s, 24f, 26f, 52f, 14f, line, stroke)
    card(s, 24f, 44f, 52f, 14f, line, stroke)
    card(s, 24f, 62f, 52f, 14f, accent, stroke)
    drawCircle(accent, 2.6f * s, Offset(31f * s, 69f * s))
    bar(s, 37f, 69f, 30f, accent, stroke)
    bar(s, 31f, 33f, 34f, line, stroke)
    bar(s, 31f, 51f, 26f, line, stroke)
}

private fun DrawScope.inboxZero(s: Float, line: Color, accent: Color, stroke: Stroke) {
    val tray = Path().apply {
        moveTo(22f * s, 56f * s); lineTo(32f * s, 30f * s); lineTo(68f * s, 30f * s); lineTo(78f * s, 56f * s)
        lineTo(78f * s, 74f * s); lineTo(22f * s, 74f * s); close()
    }
    drawPath(tray, line, style = stroke)
    val lip = Path().apply {
        moveTo(22f * s, 56f * s); lineTo(38f * s, 56f * s); lineTo(42f * s, 63f * s); lineTo(58f * s, 63f * s)
        lineTo(62f * s, 56f * s); lineTo(78f * s, 56f * s)
    }
    drawPath(lip, line, style = stroke)
    val check = Path().apply { moveTo(41f * s, 43f * s); lineTo(48f * s, 50f * s); lineTo(60f * s, 37f * s) }
    drawPath(check, accent, style = stroke)
}

private fun DrawScope.noResults(s: Float, line: Color, accent: Color, stroke: Stroke) {
    drawCircle(line, 17f * s, Offset(45f * s, 45f * s), style = stroke)
    drawLine(line, Offset(57f * s, 57f * s), Offset(72f * s, 72f * s), stroke.width * 1.3f, StrokeCap.Round)
    bar(s, 38f, 45f, 14f, accent, stroke)
}

private fun DrawScope.offline(s: Float, line: Color, accent: Color, stroke: Stroke) {
    val cloud = Path().apply {
        moveTo(30f * s, 66f * s)
        cubicTo(20f * s, 66f * s, 20f * s, 50f * s, 31f * s, 50f * s)
        cubicTo(32f * s, 38f * s, 50f * s, 34f * s, 56f * s, 45f * s)
        cubicTo(68f * s, 42f * s, 76f * s, 52f * s, 72f * s, 60f * s)
        cubicTo(76f * s, 66f * s, 72f * s, 66f * s, 70f * s, 66f * s)
        close()
    }
    drawPath(cloud, line, style = stroke)
    drawLine(accent, Offset(28f * s, 28f * s), Offset(74f * s, 76f * s), stroke.width, StrokeCap.Round)
}

private fun DrawScope.error(s: Float, line: Color, accent: Color, stroke: Stroke) {
    val tri = Path().apply {
        moveTo(50f * s, 26f * s); lineTo(76f * s, 72f * s); lineTo(24f * s, 72f * s); close()
    }
    drawPath(tri, line, style = stroke)
    drawLine(accent, Offset(50f * s, 42f * s), Offset(50f * s, 57f * s), stroke.width, StrokeCap.Round)
    drawCircle(accent, 2.2f * s, Offset(50f * s, 64f * s))
}

private fun DrawScope.done(s: Float, line: Color, accent: Color, stroke: Stroke) {
    drawCircle(line, 24f * s, center, style = stroke)
    val check = Path().apply { moveTo(39f * s, 51f * s); lineTo(47f * s, 59f * s); lineTo(62f * s, 42f * s) }
    drawPath(check, accent, style = Stroke(stroke.width * 1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.projects(s: Float, line: Color, accent: Color, stroke: Stroke) {
    val folder = Path().apply {
        moveTo(24f * s, 34f * s); lineTo(42f * s, 34f * s); lineTo(47f * s, 40f * s); lineTo(76f * s, 40f * s)
        lineTo(76f * s, 72f * s); lineTo(24f * s, 72f * s); close()
    }
    drawPath(folder, line, style = stroke)
    drawLine(accent, Offset(50f * s, 49f * s), Offset(50f * s, 63f * s), stroke.width, StrokeCap.Round)
    drawLine(accent, Offset(43f * s, 56f * s), Offset(57f * s, 56f * s), stroke.width, StrokeCap.Round)
}
