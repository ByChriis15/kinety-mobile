package com.apps.kinety_mobile.ui.components

import com.apps.kinety_mobile.platform.parseColorArgb
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.ui.theme.LocalKinetyColors

/**
 * Ambient atmospheric backdrop matching Kinety Web's subtle theme-tinted radial glow.
 */
@Composable
fun KinetyBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val glow = LocalKinetyColors.current.accentGlow
    val isDark = LocalKinetyColors.current.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                val radius = size.width * 0.95f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glow.copy(alpha = if (isDark) 0.26f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, -size.width * 0.1f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(size.width * 0.85f, -size.width * 0.1f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glow.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.1f, size.height * 0.28f),
                        radius = radius * 0.7f
                    ),
                    radius = radius * 0.7f,
                    center = Offset(size.width * 0.1f, size.height * 0.28f)
                )
            },
        content = content
    )
}

/**
 * Micro-skeuomorphic elevated surface card with specular top bevel & subtle shadow.
 */
@Composable
fun KinetySurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = LocalKinetyColors.current
    val bevelBorder = Brush.verticalGradient(
        colors = listOf(extra.topBevel, MaterialTheme.colorScheme.outline)
    )
    val baseModifier = modifier
        .shadow(
            elevation = if (extra.isDark) elevation else elevation * 0.55f,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (extra.isDark) 0.55f else 0.18f),
            spotColor = Color.Black.copy(alpha = if (extra.isDark) 0.55f else 0.18f)
        )
        .clip(shape)
        .background(containerColor)
        .border(width = 1.dp, brush = bevelBorder, shape = shape)

    Box(
        modifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier,
        content = content
    )
}

/**
 * Tactile circular icon button with micro-skeuomorphic bevel for mobile screen headers.
 */
@Composable
fun KinetyHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean = false,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    val extra = LocalKinetyColors.current
    val bg = when {
        isPrimary -> MaterialTheme.colorScheme.primary
        isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val tint = when {
        isPrimary -> MaterialTheme.colorScheme.onPrimary
        isActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderBrush = if (isPrimary) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), MaterialTheme.colorScheme.primary))
    } else {
        Brush.verticalGradient(listOf(extra.topBevel, MaterialTheme.colorScheme.outline))
    }

    Box(
        modifier = Modifier
            .size(38.dp)
            .shadow(if (isPrimary) 8.dp else 3.dp, CircleShape, spotColor = if (isPrimary) MaterialTheme.colorScheme.primary else Color.Black)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderBrush, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Compact workspace badge pill shown in screen headers.
 */
@Composable
fun WorkspaceBadgePill(name: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = name.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Compact KPI stat pill for My Work / Dashboard headers.
 */
@Composable
fun KinetyKpiTile(
    label: String,
    count: Int,
    accentColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isSelected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
    val border = if (isSelected) accentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                letterSpacing = (-0.2).sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = count.toString(),
            fontFamily = FontFamily.Monospace,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(parseColorArgb(hex.trim()))
    } catch (_: Exception) {
        fallback
    }
}
