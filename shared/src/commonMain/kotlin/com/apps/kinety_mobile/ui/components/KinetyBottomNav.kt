package com.apps.kinety_mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import com.apps.kinety_mobile.ui.theme.KinetyElevation
import com.apps.kinety_mobile.ui.theme.KinetyMotion
import com.apps.kinety_mobile.ui.theme.LocalReduceMotion
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.ui.navigation.Screen
import com.apps.kinety_mobile.ui.theme.InboxBadgeBlue
import com.apps.kinety_mobile.ui.theme.LocalKinetyColors
import com.apps.kinety_mobile.ui.theme.StatusBusyAmber

/**
 * Bottom Navbar adaptado por plataforma:
 * - Android y demás plataformas: cápsula flotante micro-skeuomorphic ([KinetyDefaultBottomNav]).
 * - iOS: `UITabBar` nativo de UIKit con Liquid Glass (iOS 26+) / material translúcido nativo.
 */
@Composable
expect fun KinetyBottomNav(
    currentRoute: String,
    unreadCount: Int,
    myIssuesCount: Int,
    isSectionsOpen: Boolean,
    agentBusy: Boolean,
    hasPendingAgentAction: Boolean,
    onNavigate: (String) -> Unit,
    onToggleSections: () -> Unit,
    onCarionClick: () -> Unit,
    modifier: Modifier = Modifier
)

/**
 * Dual Floating Micro-Skeuomorphic Bottom Navbar matching Kinety Web's MobileFloatingNavbar + CarionBubble.
 */
@Composable
internal fun KinetyDefaultBottomNav(
    currentRoute: String,
    unreadCount: Int,
    myIssuesCount: Int,
    isSectionsOpen: Boolean,
    agentBusy: Boolean,
    hasPendingAgentAction: Boolean,
    onNavigate: (String) -> Unit,
    onToggleSections: () -> Unit,
    onCarionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalKinetyColors.current
    val capsuleBorder = Brush.verticalGradient(
        colors = listOf(extra.topBevel, MaterialTheme.colorScheme.outline)
    )

    val haptics = rememberKinetyHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Cápsula con las secciones principales: ícono + nombre, para que se entienda sin adivinar.
        Row(
            modifier = Modifier
                .weight(1f)
                .height(62.dp)
                .shadow(
                    elevation = KinetyElevation.floating,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f))
                .border(width = 1.dp, brush = capsuleBorder, shape = CircleShape)
                .selectableGroup()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CapsuleNavButton(
                icon = Icons.Outlined.Notifications,
                label = "Inbox",
                isSelected = currentRoute == Screen.Inbox.route,
                badgeCount = unreadCount,
                badgeDescription = "sin leer",
                badgeColor = InboxBadgeBlue,
                badgeTextColor = Color.White,
                onClick = { haptics.tap(); onNavigate(Screen.Inbox.route) },
                modifier = Modifier.weight(1f)
            )

            CapsuleNavButton(
                icon = Icons.Outlined.AccountCircle,
                label = "Mi trabajo",
                isSelected = currentRoute == Screen.Feed.route,
                badgeCount = myIssuesCount,
                badgeDescription = "issues activas",
                badgeColor = MaterialTheme.colorScheme.primary,
                badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { haptics.tap(); onNavigate(Screen.Feed.route) },
                modifier = Modifier.weight(1f)
            )

            CapsuleNavButton(
                icon = Icons.Outlined.Folder,
                label = "Proyectos",
                isSelected = currentRoute == Screen.Projects.route,
                badgeCount = 0,
                badgeDescription = "",
                badgeColor = MaterialTheme.colorScheme.primary,
                badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { haptics.tap(); onNavigate(Screen.Projects.route) },
                modifier = Modifier.weight(1f)
            )

            CapsuleNavButton(
                icon = Icons.Outlined.GridView,
                label = "Más",
                isSelected = isSectionsOpen || currentRoute in MoreRoutes,
                badgeCount = 0,
                badgeDescription = "",
                badgeColor = MaterialTheme.colorScheme.primary,
                badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { haptics.tap(); onToggleSections() },
                modifier = Modifier.weight(1f),
                isTab = false,
                accessibilityLabel = "Más secciones, espacios de trabajo y cuenta"
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Burbuja de Carion, separada de la cápsula para no tapar el contenido ni competir con las pestañas.
        CarionFloatingBubble(
            agentBusy = agentBusy,
            hasPendingAction = hasPendingAgentAction,
            onClick = { haptics.tap(); onCarionClick() }
        )
    }
}

/** Secciones que viven dentro de «Más»: la pestaña queda marcada mientras estás en una de ellas. */
internal val MoreRoutes = setOf(Screen.Settings.route, Screen.RemoteReview.route, Screen.Tickets.route)

@Composable
private fun CapsuleNavButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    badgeCount: Int,
    badgeDescription: String,
    badgeColor: Color,
    badgeTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isTab: Boolean = true,
    accessibilityLabel: String = label
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = KinetyMotion.tween(KinetyMotion.MICRO),
        label = "capsuleBtnBg"
    )
    val tint by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = KinetyMotion.tween(KinetyMotion.MICRO),
        label = "capsuleBtnTint"
    )
    val spoken = buildString {
        append(accessibilityLabel)
        if (badgeCount > 0) append(", $badgeCount $badgeDescription")
    }

    Column(
        modifier = modifier
            .height(52.dp)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(bgColor)
            .pressScale(interactionSource, 0.94f)
            .then(
                if (isTab) {
                    Modifier.selectable(
                        selected = isSelected,
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = onClick
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick
                    )
                }
            )
            .clearAndSetSemantics {
                contentDescription = spoken
                role = if (isTab) Role.Tab else Role.Button
                if (isTab) selected = isSelected
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-5).dp)
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = badgeTextColor,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp, letterSpacing = 0.sp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CarionFloatingBubble(
    agentBusy: Boolean,
    hasPendingAction: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val extra = LocalKinetyColors.current

    val reduceMotion = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "carionBubble")
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (agentBusy) 4000 else 20000, easing = LinearEasing)
        ),
        label = "orbit1"
    )
    val pulseScale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = when {
            reduceMotion -> 0.96f
            agentBusy -> 1.10f
            else -> 1.02f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (agentBusy) 900 else 2400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val bobOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reduceMotion) 0f else -1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )

    Box(
        modifier = modifier
            .size(62.dp)
            .clearAndSetSemantics {
                contentDescription = when {
                    hasPendingAction -> "Carion, asistente. Tiene una acción esperando tu confirmación"
                    agentBusy -> "Carion, asistente. Trabajando"
                    else -> "Abrir Carion, asistente"
                }
                role = Role.Button
                onClick(label = "Abrir Carion") { onClick(); true }
            },
        contentAlignment = Alignment.Center
    ) {
        // Outer dashed celestial ring
        Canvas(
            modifier = Modifier
                .size(62.dp)
                .scale(pulseScale)
                .rotate(if (reduceMotion) 0f else outerRotation)
        ) {
            drawCircle(
                color = primary.copy(alpha = 0.28f),
                style = Stroke(
                    width = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )
        }

        // Glow bloom
        Box(
            modifier = Modifier
                .size(56.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(extra.accentGlow.copy(alpha = 0.45f))
        )

        // Main tactile bubble
        Box(
            modifier = Modifier
                .size(54.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = primary,
                    spotColor = primary
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primary,
                            extra.accentSecondary.copy(alpha = 0.92f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.35f), primary.copy(alpha = 0.4f))
                    ),
                    shape = CircleShape
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            KinetyFoxLogo(
                linesColor = onPrimary,
                facetsColor = onPrimary.copy(alpha = 0.72f),
                modifier = Modifier
                    .size(34.dp)
                    .offset(y = bobOffset.dp)
            )

            if (agentBusy || hasPendingAction) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(StatusBusyAmber)
                        .border(1.5.dp, primary, CircleShape)
                )
            }
        }
    }
}
