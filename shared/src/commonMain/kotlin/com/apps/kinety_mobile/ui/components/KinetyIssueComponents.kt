package com.apps.kinety_mobile.ui.components

import com.apps.kinety_mobile.platform.searchMatchRanges
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.remember
import com.apps.kinety_mobile.ui.theme.KinetyMono
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.LocalKinetySemantic
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.data.model.IssuePriority
import com.apps.kinety_mobile.data.model.IssueStatus
import com.apps.kinety_mobile.data.model.IssueType
import com.apps.kinety_mobile.ui.theme.InboxBadgeBlue
import com.apps.kinety_mobile.ui.theme.LocalKinetyColors
import com.apps.kinety_mobile.ui.theme.PriorityHigh
import com.apps.kinety_mobile.ui.theme.PriorityMedium
import com.apps.kinety_mobile.ui.theme.PriorityUrgent
import kotlin.math.abs

/**
 * Custom Canvas-drawn status icon matching Kinety Web (Linear-style):
 * - BACKLOG: dashed circle
 * - TODO: hollow circle ring
 * - IN_PROGRESS: ring with filled inner half-circle
 * - DONE: filled emerald circle with crisp checkmark
 * - CANCELLED: muted circle with diagonal cross
 */
@Composable
fun IssueStatusIcon(
    status: IssueStatus,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    contentDescription: String? = null
) {
    val color = status.color
    val described = if (contentDescription != null) modifier.semantics { this.contentDescription = contentDescription } else modifier
    Canvas(modifier = described.size(size)) {
        val strokeWidth = 1.6.dp.toPx()
        val radius = (this.size.minDimension - strokeWidth) / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        when (status) {
            IssueStatus.BACKLOG -> {
                drawCircle(
                    color = color.copy(alpha = 0.85f),
                    radius = radius,
                    center = center,
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(2.4.dp.toPx(), 2.4.dp.toPx()),
                            0f
                        )
                    )
                )
            }

            IssueStatus.TODO -> {
                drawCircle(
                    color = color,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
            }

            IssueStatus.IN_PROGRESS -> {
                drawCircle(
                    color = color,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                val innerRadius = radius - strokeWidth * 1.15f
                if (innerRadius > 0f) {
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                        size = Size(innerRadius * 2f, innerRadius * 2f)
                    )
                }
            }

            IssueStatus.DONE -> {
                drawCircle(
                    color = color,
                    radius = this.size.minDimension / 2f,
                    center = center
                )
                val checkPath = Path().apply {
                    moveTo(this@Canvas.size.width * 0.28f, this@Canvas.size.height * 0.52f)
                    lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.68f)
                    lineTo(this@Canvas.size.width * 0.74f, this@Canvas.size.height * 0.35f)
                }
                drawPath(
                    path = checkPath,
                    color = Color.White,
                    style = Stroke(
                        width = 1.7.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            IssueStatus.CANCELLED -> {
                drawCircle(
                    color = color.copy(alpha = 0.85f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                val inset = this.size.minDimension * 0.33f
                drawLine(
                    color = color.copy(alpha = 0.85f),
                    start = Offset(inset, inset),
                    end = Offset(this.size.width - inset, this.size.height - inset),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = color.copy(alpha = 0.85f),
                    start = Offset(this.size.width - inset, inset),
                    end = Offset(inset, this.size.height - inset),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Compact issue type pill matching Kinety Web:
 * - ISSUE: dark crimson rounded pill with red target/dot ring
 * - FEATURE: soft indigo/violet rounded pill with sparkle icon
 */
@Composable
fun IssueTypeBadge(
    type: IssueType,
    modifier: Modifier = Modifier
) {
    val isDark = LocalKinetyColors.current.isDark
    val semantic = LocalKinetySemantic.current
    when (type) {
        IssueType.ISSUE -> {
            val accent = semantic.bug
            val bg = semantic.bugContainer
            val border = accent.copy(alpha = if (isDark) 0.28f else 0.32f)
            Box(
                modifier = modifier
                    .size(width = 22.dp, height = 18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .border(0.8.dp, border, RoundedCornerShape(6.dp))
                    .semantics { contentDescription = "Bug" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(10.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = accent,
                        radius = size.minDimension * 0.42f,
                        center = c,
                        style = Stroke(width = 1.25.dp.toPx())
                    )
                    drawCircle(
                        color = accent,
                        radius = size.minDimension * 0.16f,
                        center = c
                    )
                }
            }
        }

        IssueType.FEATURE -> {
            val accent = semantic.feature
            val bg = semantic.featureContainer
            val border = accent.copy(alpha = if (isDark) 0.30f else 0.32f)
            Box(
                modifier = modifier
                    .size(width = 22.dp, height = 18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .border(0.8.dp, border, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Feature",
                    tint = accent,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Compact 4-bar signal-meter priority indicator matching Kinety Web.
 */
@Composable
fun PrioritySignalBadge(
    priority: IssuePriority,
    modifier: Modifier = Modifier
) {
    val isDark = LocalKinetyColors.current.isDark
    val activeBars = when (priority) {
        IssuePriority.URGENT -> 4
        IssuePriority.HIGH -> 3
        IssuePriority.MEDIUM -> 2
        IssuePriority.LOW -> 1
        IssuePriority.NONE -> 0
    }
    val activeColor = when (priority) {
        IssuePriority.URGENT -> PriorityUrgent
        IssuePriority.HIGH -> PriorityHigh
        IssuePriority.MEDIUM -> InboxBadgeBlue
        IssuePriority.LOW -> PriorityMedium.copy(alpha = 0.85f)
        IssuePriority.NONE -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.24f else 0.22f)
    val containerBg = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Box(
        modifier = modifier
            .size(width = 26.dp, height = 22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(containerBg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
            .semantics { contentDescription = "Prioridad ${priority.displayName.lowercase()}" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 14.dp, height = 11.dp)) {
            val barCount = 4
            val gap = 1.6.dp.toPx()
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            val heights = listOf(0.32f, 0.54f, 0.76f, 1.0f)

            for (i in 0 until barCount) {
                val barHeight = size.height * heights[i]
                val left = i * (barWidth + gap)
                val top = size.height - barHeight
                val barColor = if (i < activeBars) activeColor else inactiveColor
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                )
            }
        }
    }
}

/**
 * Avatar del responsable: iniciales sobre un tono estable por nombre.
 * Sin responsable: anillo punteado con una silueta, que se lee como «sin asignar» y no como un hueco.
 */
@Composable
fun IssueAssigneeAvatar(
    assigneeName: String?,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val cleanName = assigneeName?.trim().orEmpty()
    if (cleanName.isBlank()) {
        val ring = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        Box(
            modifier = modifier
                .size(size)
                .semantics { contentDescription = "Sin asignar" },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(size)) {
                val w = 1.dp.toPx()
                drawCircle(
                    color = ring,
                    radius = (this.size.minDimension - w) / 2f,
                    style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2.dp.toPx(), 2.dp.toPx()), 0f))
                )
            }
            Icon(
                imageVector = Icons.Outlined.PersonOutline,
                contentDescription = null,
                tint = ring,
                modifier = Modifier.size(size * 0.6f)
            )
        }
    } else {
        val avatarColor = avatarColorForName(cleanName, LocalKinetySemantic.current.avatarPalette)
        val initials = initialsFor(cleanName)
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(avatarColor.copy(alpha = 0.24f))
                .border(1.dp, avatarColor.copy(alpha = 0.55f), CircleShape)
                .semantics { contentDescription = "Asignada a $cleanName" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (initials.length > 1) 8.5.sp else 9.5.sp,
                    letterSpacing = 0.sp
                ),
                fontWeight = FontWeight.Bold,
                color = avatarColor,
                maxLines = 1
            )
        }
    }
}

/** Iniciales de un nombre: dos letras como máximo. */
fun initialsFor(name: String): String {
    val clean = name.trim()
    return clean
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifBlank { clean.take(1).uppercase() }
}

private val DefaultAvatarPalette = listOf(
    Color(0xFF7C6CF6),
    Color(0xFF3B82F6),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFFFF6224),
    Color(0xFF06B6D4)
)

fun avatarColorForName(name: String, palette: List<Color> = DefaultAvatarPalette): Color {
    val idx = abs(name.lowercase().hashCode()) % palette.size
    return palette[idx]
}

/**
 * Fila de issue como en la web: [Estado] [CÓDIGO] [Tipo] [Título] [Prioridad] [Responsable].
 * El título puede ocupar dos líneas; toda la fila es un solo objetivo táctil y se lee de corrido
 * con el lector de pantalla. La pulsación larga abre el menú contextual si se pasa [onLongClick].
 */
@Composable
fun KinetyIssueRow(
    issue: Issue,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProjectKeyPrefix: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    highlightQuery: String = ""
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KinetySpacing.touchTarget)
            .kinetyClickable(
                onClickLabel = "Abrir issue",
                onLongClickLabel = if (onLongClick != null) "Más acciones" else null,
                onLongClick = onLongClick,
                pressedScale = 0.985f,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IssueStatusIcon(
            status = issue.status,
            size = 15.dp,
            contentDescription = "Estado ${issue.status.displayName}"
        )

        Spacer(modifier = Modifier.width(9.dp))

        Text(
            text = issue.code,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = KinetyMono,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 48.dp, max = 72.dp)
        )

        Spacer(modifier = Modifier.width(6.dp))

        IssueTypeBadge(type = issue.type)

        Spacer(modifier = Modifier.width(9.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightedText(issue.title, highlightQuery),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (showProjectKeyPrefix && issue.projectName.isNotBlank()) {
                Text(
                    text = issue.projectName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        PrioritySignalBadge(priority = issue.priority)

        Spacer(modifier = Modifier.width(8.dp))

        IssueAssigneeAvatar(
            assigneeName = issue.assigneeName,
            size = 22.dp
        )
    }
}

/**
 * Collapsible status group header + unified rounded dark container card with hairline dividers,
 * matching Kinety Web's grouped issues list.
 */
@Composable
fun KinetyIssueGroupSection(
    status: IssueStatus,
    issues: List<Issue>,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onIssueClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    showProjectSubtitle: Boolean = false,
    onIssueLongClick: ((Issue) -> Unit)? = null,
    highlightQuery: String = ""
) {
    val extra = LocalKinetyColors.current
    val groupShape = RoundedCornerShape(14.dp)
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            extra.topBevel.copy(alpha = if (extra.isDark) 0.14f else 0.7f),
            MaterialTheme.colorScheme.outline
        )
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Status Group Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .heightIn(min = KinetySpacing.touchTarget)
                .clickable(onClickLabel = if (isCollapsed) "Expandir grupo" else "Colapsar grupo", onClick = onToggleCollapse)
                .semantics(mergeDescendants = true) { heading() }
                .padding(horizontal = 4.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IssueStatusIcon(status = status, size = 16.dp)
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = status.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isCollapsed) Icons.AutoMirrored.Outlined.KeyboardArrowRight else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = issues.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = KinetyMono,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = !isCollapsed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Spacer(modifier = Modifier.height(2.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = if (extra.isDark) 0.72f else 0.96f
                        )
                    )
                    .border(width = 1.dp, brush = borderBrush, shape = groupShape)
            ) {
                issues.forEachIndexed { index, issue ->
                    KinetyIssueRow(
                        issue = issue,
                        onClick = { onIssueClick(issue.id) },
                        showProjectKeyPrefix = showProjectSubtitle,
                        onLongClick = onIssueLongClick?.let { cb -> { cb(issue) } },
                        highlightQuery = highlightQuery
                    )
                    if (index < issues.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

/** Resalta en [text] las coincidencias de la búsqueda (sin distinguir tildes). */
@Composable
fun highlightedText(text: String, query: String): AnnotatedString {
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    return remember(text, query, highlight) {
        val ranges = searchMatchRanges(text, query)
        buildAnnotatedString {
            append(text)
            ranges.forEach { r ->
                addStyle(SpanStyle(background = highlight, fontWeight = FontWeight.SemiBold), r.first, r.last + 1)
            }
        }
    }
}
