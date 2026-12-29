package com.apps.kinety_mobile.ui.components

import com.apps.kinety_mobile.ui.theme.KinetyMono
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.data.model.Workspace
import com.apps.kinety_mobile.ui.navigation.Screen
import com.apps.kinety_mobile.ui.theme.InboxBadgeBlue
import com.apps.kinety_mobile.ui.theme.LocalKinetyColors

/**
 * Floating Sections Modal & Workspace Switcher matching Kinety Web's MobileSectionsModal.
 */
@Composable
fun MobileSectionsModal(
    isOpen: Boolean,
    currentRoute: String,
    workspaces: List<Workspace>,
    activeWorkspace: Workspace?,
    unreadCount: Int,
    myIssuesCount: Int,
    onDismiss: () -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onCreateWorkspace: () -> Unit,
    onNavigate: (String) -> Unit,
    onNewIssue: () -> Unit,
    onOpenCarion: () -> Unit,
    onLogout: () -> Unit
) {
    val extra = LocalKinetyColors.current
    var confirmLogout by remember { mutableStateOf(false) }
    if (confirmLogout) {
        KinetyConfirmDialog(
            title = "¿Cerrar sesión?",
            message = "Saldrás de Kinety en este dispositivo. Tus issues y proyectos siguen guardados en tu cuenta.",
            confirmLabel = "Cerrar sesión",
            destructive = true,
            onConfirm = {
                onDismiss()
                onLogout()
            },
            onDismiss = { confirmLogout = false }
        )
    }
    val currentIndex = remember(workspaces, activeWorkspace) {
        workspaces.indexOfFirst { it.id == activeWorkspace?.id }.coerceAtLeast(0)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop scrim
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // Popover Card anchored above bottom capsule
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }) + scaleIn(initialScale = 0.95f),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 4 }) + scaleOut(targetScale = 0.95f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 82.dp)
        ) {
            val borderBrush = Brush.verticalGradient(
                listOf(extra.topBevel, MaterialTheme.colorScheme.outline)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .shadow(24.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f))
                    .border(1.dp, borderBrush, RoundedCornerShape(22.dp))
            ) {
                // Header: Workspace Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (activeWorkspace?.name ?: "K").take(1).uppercase(),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeWorkspace?.name ?: "Kinety Workspace",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (workspaces.size > 1) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${currentIndex + 1}/${workspaces.size}",
                                        fontFamily = KinetyMono,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = (activeWorkspace?.plan ?: "workspace").uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (workspaces.size > 1) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            ) {
                                SmallIconBtn(Icons.Outlined.ChevronLeft, "Anterior") {
                                    val prev = (currentIndex - 1 + workspaces.size) % workspaces.size
                                    onSwitchWorkspace(workspaces[prev].id)
                                }
                                SmallIconBtn(Icons.Outlined.ChevronRight, "Siguiente") {
                                    val next = (currentIndex + 1) % workspaces.size
                                    onSwitchWorkspace(workspaces[next].id)
                                }
                            }
                        }

                        SmallIconBtn(Icons.Outlined.Add, "Crear workspace") {
                            onDismiss()
                            onCreateWorkspace()
                        }

                        SmallIconBtn(Icons.Outlined.Tune, "Ajustes") {
                            onDismiss()
                            onNavigate(Screen.Settings.route)
                        }

                        SmallIconBtn(Icons.Outlined.Close, "Cerrar", onDismiss)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Menu items
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SectionMenuItem(
                        icon = Icons.Outlined.Add,
                        label = "Nueva issue",
                        isActive = false,
                        onClick = {
                            onDismiss()
                            onNewIssue()
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.Notifications,
                        label = "Inbox",
                        isActive = currentRoute == Screen.Inbox.route,
                        badge = unreadCount,
                        badgeColor = InboxBadgeBlue,
                        badgeTextColor = Color.White,
                        onClick = {
                            onDismiss()
                            onNavigate(Screen.Inbox.route)
                        }
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.AccountCircle,
                        label = "Mi trabajo",
                        isActive = currentRoute == Screen.Feed.route,
                        badge = myIssuesCount,
                        badgeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        badgeTextColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            onDismiss()
                            onNavigate(Screen.Feed.route)
                        }
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.Folder,
                        label = "Proyectos",
                        isActive = currentRoute == Screen.Projects.route,
                        onClick = {
                            onDismiss()
                            onNavigate(Screen.Projects.route)
                        }
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.ConfirmationNumber,
                        label = "Soporte",
                        isActive = currentRoute == Screen.Tickets.route,
                        onClick = {
                            onDismiss()
                            onNavigate(Screen.Tickets.route)
                        }
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.CastConnected,
                        label = "Remote Review",
                        isActive = currentRoute == Screen.RemoteReview.route,
                        onClick = {
                            onDismiss()
                            onNavigate(Screen.RemoteReview.route)
                        }
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.AutoAwesome,
                        label = "Carion AI",
                        isActive = false,
                        onClick = {
                            onDismiss()
                            onOpenCarion()
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )

                    SectionMenuItem(
                        icon = Icons.Outlined.Settings,
                        label = "Ajustes y Temas",
                        isActive = currentRoute == Screen.Settings.route,
                        onClick = {
                            onDismiss()
                            onNavigate(Screen.Settings.route)
                        }
                    )

                    SectionMenuItem(
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        label = "Cerrar sesión",
                        isActive = false,
                        isDestructive = true,
                        onClick = { confirmLogout = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallIconBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SectionMenuItem(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    badge: Int = 0,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    badgeTextColor: Color = MaterialTheme.colorScheme.onPrimary,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = when {
        isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val borderColor = when {
        isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val textColor = when {
        isDestructive -> MaterialTheme.colorScheme.error
        isActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val iconTint = when {
        isDestructive -> MaterialTheme.colorScheme.error
        isActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
            )
        }

        if (badge > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeColor)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badge > 99) "99+" else badge.toString(),
                    color = badgeTextColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
