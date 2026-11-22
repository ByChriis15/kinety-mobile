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
import androidx.compose.material.icons.rounded.UnfoldMore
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
 * Dual Floating Micro-Skeuomorphic Bottom Navbar matching Kinety Web's MobileFloatingNavbar + CarionBubble.
 */
@Composable
fun KinetyBottomNav(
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left/Center Floating Capsule
        Row(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.55f)
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f))
                .border(width = 1.dp, brush = capsuleBorder, shape = CircleShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CapsuleNavButton(
                icon = Icons.Outlined.Notifications,
                contentDescription = "Inbox",
                isSelected = currentRoute == Screen.Inbox.route,
                badgeCount = unreadCount,
                badgeColor = InboxBadgeBlue,
                badgeTextColor = Color.White,
                onClick = { onNavigate(Screen.Inbox.route) },
                modifier = Modifier.weight(1f)
            )

            CapsuleNavButton(
                icon = Icons.Outlined.AccountCircle,
                contentDescription = "Mi Trabajo",
                isSelected = currentRoute == Screen.Feed.route,
                badgeCount = myIssuesCount,
                badgeColor = MaterialTheme.colorScheme.primary,
                badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { onNavigate(Screen.Feed.route) },
                modifier = Modifier.weight(1f)
            )

            CapsuleNavButton(
                icon = Icons.Outlined.Folder,
                contentDescription = "Proyectos",
                isSelected = currentRoute == Screen.Projects.route,
                badgeCount = 0,
                badgeColor = MaterialTheme.colorScheme.primary,
                badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { onNavigate(Screen.Projects.route) },
                modifier = Modifier.weight(1f)
            )

            CapsuleNavButton(
                icon = Icons.Rounded.UnfoldMore,
                contentDescription = "Secciones",
                isSelected = isSectionsOpen,
                badgeCount = 0,
                badgeColor = MaterialTheme.colorScheme.primary,
                badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onToggleSections,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Independent Carion AI Floating Bubble
        CarionFloatingBubble(
            agentBusy = agentBusy,
            hasPendingAction = hasPendingAgentAction,
            onClick = onCarionClick
        )
    }
}

@Composable
private fun CapsuleNavButton(
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean,
    badgeCount: Int,
    badgeColor: Color,
    badgeTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
        label = "capsuleBtnBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.Transparent,
        label = "capsuleBtnBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "capsuleBtnTint"
    )

    Box(
        modifier = modifier
            .height(44.dp)
            .padding(horizontal = 2.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 9.dp, y = (-6).dp)
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = badgeTextColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 10.sp
                    )
                }
            }
        }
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

    val transition = rememberInfiniteTransition(label = "carionBubble")
    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (agentBusy) 4000 else 14000, easing = LinearEasing)
        ),
        label = "orbit1"
    )
    val pulseScale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (agentBusy) 1.12f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (agentBusy) 900 else 2400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val bobOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = -2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )

    Box(
        modifier = modifier.size(62.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer dashed celestial ring
        Canvas(
            modifier = Modifier
                .size(62.dp)
                .scale(pulseScale)
                .rotate(outerRotation)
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
