package com.apps.kinety_mobile.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.PRIVACY_URL
import com.apps.kinety_mobile.platform.TERMS_URL
import com.apps.kinety_mobile.platform.ui.rememberNotificationPermissionState
import com.apps.kinety_mobile.platform.ui.supportsDeviceNotifications
import com.apps.kinety_mobile.ui.components.ConfirmDeleteDialog
import com.apps.kinety_mobile.ui.components.FloatingBarScreenInsets
import com.apps.kinety_mobile.ui.components.KinetyBackdrop
import com.apps.kinety_mobile.ui.components.KinetySnackbarHost
import com.apps.kinety_mobile.ui.components.floatingBarBottomPadding
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import com.apps.kinety_mobile.ui.theme.KinetyMono
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.LocalKinetySemantic
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics

/** El restablecimiento del catálogo demo local sigue en el código pero ya no se ofrece en pantalla. */
private const val SHOW_DEMO_RESET = false

@Composable
fun SettingsRoute(
    onLogout: () -> Unit
) {
    val viewModel: SettingsViewModel = viewModel(factory = KinetyViewModelFactory.Factory)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                SettingsUiEvent.LoggedOut -> onLogout()
            }
        }
    }

    SettingsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSelectTheme = viewModel::setThemeMode,
        onSetHaptics = viewModel::setHapticsEnabled,
        onToggleNotifications = viewModel::setNotificationsEnabled,
        onSendTestNotification = viewModel::sendTestNotification,
        onSyncCloud = viewModel::syncWithCloud,
        onResetSeedData = viewModel::resetSeedData,
        onConfirmLogout = viewModel::logout
    )
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    snackbarHostState: SnackbarHostState,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onSyncCloud: () -> Unit,
    onResetSeedData: () -> Unit,
    onConfirmLogout: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val haptics = rememberKinetyHaptics()
    val uriHandler = LocalUriHandler.current

    KinetyBackdrop {
        Scaffold(
            snackbarHost = { KinetySnackbarHost(snackbarHostState, bottomOffset = 76.dp) },
            containerColor = Color.Transparent,
            contentWindowInsets = FloatingBarScreenInsets
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = KinetySpacing.screen, vertical = KinetySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(KinetySpacing.xl)
            ) {
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )

                ProfileCard(uiState)

                // Temas
                Column {
                    SectionLabel("TEMAS DE KINETY")
                    Spacer(Modifier.height(KinetySpacing.sm))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm),
                        contentPadding = PaddingValues(end = KinetySpacing.xs)
                    ) {
                        items(AppThemeMode.entries) { mode ->
                            val isSelected = uiState.themeMode == mode
                            Column(
                                modifier = Modifier
                                    .width(112.dp)
                                    .heightIn(min = KinetySpacing.touchTarget)
                                    .clip(KinetyRadius.card)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        shape = KinetyRadius.card
                                    )
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            haptics.tap()
                                            onSelectTheme(mode)
                                        }
                                    )
                                    .padding(KinetySpacing.md),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(mode.swatchBg)
                                        .border(1.5.dp, mode.swatchPrimary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = mode.swatchPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(mode.swatchPrimary)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(KinetySpacing.sm))
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Vibración
                Column {
                    SectionLabel("INTERACCIÓN")
                    Spacer(Modifier.height(KinetySpacing.sm))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KinetyRadius.card)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
                            .toggleable(
                                value = uiState.hapticsEnabled,
                                role = Role.Switch,
                                onValueChange = { enabled ->
                                    haptics.toggle(enabled)
                                    onSetHaptics(enabled)
                                }
                            )
                            .heightIn(min = KinetySpacing.touchTarget)
                            .padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Vibration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(KinetySpacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Vibración",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                "Una vibración suave al tocar, deslizar o completar una acción.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(KinetySpacing.md))
                        Switch(checked = uiState.hapticsEnabled, onCheckedChange = null)
                    }
                }

                // Notificaciones nativas del dispositivo (Android)
                if (supportsDeviceNotifications) {
                    val (hasSystemPermission, requestNotificationPermission) =
                        rememberNotificationPermissionState { granted ->
                            if (granted) onToggleNotifications(true)
                        }
                    Column {
                        SectionLabel("NOTIFICACIONES")
                        Spacer(Modifier.height(KinetySpacing.sm))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(KinetyRadius.card)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
                                .padding(KinetySpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = KinetySpacing.md)) {
                                    Text(
                                        text = "Alertas del dispositivo",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = if (!hasSystemPermission) {
                                            "Permiso del sistema pendiente. Actívalo para recibir alertas de issues e invitaciones."
                                        } else {
                                            "Recibe alertas en tiempo real y en segundo plano con acceso directo a la issue."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.notificationsEnabled && hasSystemPermission,
                                    onCheckedChange = { checked ->
                                        haptics.toggle(checked)
                                        if (checked && !hasSystemPermission) {
                                            requestNotificationPermission()
                                        } else {
                                            onToggleNotifications(checked)
                                        }
                                    }
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    if (!hasSystemPermission) {
                                        requestNotificationPermission()
                                    } else {
                                        onSendTestNotification()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = KinetySpacing.touchTarget),
                                shape = KinetyRadius.small
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(KinetySpacing.sm))
                                Text(
                                    text = if (!hasSystemPermission) "Permitir notificaciones" else "Enviar notificación de prueba",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Sincronización
                if (uiState.authMode != AuthMode.LOCAL) {
                    Column {
                        SectionLabel("SINCRONIZACIÓN")
                        Spacer(Modifier.height(KinetySpacing.sm))
                        Button(
                            onClick = onSyncCloud,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = KinetySpacing.touchTarget),
                            shape = KinetyRadius.small,
                            enabled = !uiState.isSyncing
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(KinetySpacing.sm))
                                Text("Sincronizando…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(KinetySpacing.sm))
                                Text("Sincronizar con Kinety", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (SHOW_DEMO_RESET && uiState.authMode == AuthMode.LOCAL) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = KinetyRadius.small
                    ) { Text("Restaurar Catálogo Demo Local") }
                }

                AboutSection(
                    version = uiState.appVersion,
                    onOpenTerms = { uriHandler.openUri(TERMS_URL) },
                    onOpenPrivacy = { uriHandler.openUri(PRIVACY_URL) }
                )

                Button(
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = KinetySpacing.touchTarget),
                    shape = KinetyRadius.small,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(KinetySpacing.sm))
                    Text(
                        "Cerrar sesión",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onError
                    )
                }

                Spacer(Modifier.height(floatingBarBottomPadding(88.dp)))
            }
        }
    }

    if (showResetDialog) {
        ConfirmDeleteDialog(
            title = "Restaurar datos de ejemplo",
            message = "¿Deseas restablecer los proyectos, módulos e issues locales de ejemplo?",
            onConfirm = {
                showResetDialog = false
                onResetSeedData()
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showLogoutDialog) {
        ConfirmDeleteDialog(
            title = "¿Cerrar sesión?",
            message = "Saldrás de tu cuenta en este dispositivo. Para volver a ver tus proyectos e issues tendrás que iniciar sesión otra vez.",
            confirmLabel = "Cerrar sesión",
            onConfirm = {
                showLogoutDialog = false
                onConfirmLogout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
private fun ProfileCard(uiState: SettingsUiState) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
            .padding(KinetySpacing.lg)
            .semantics(mergeDescendants = true) { }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.userName.split(" ").take(2)
                        .mapNotNull { it.firstOrNull()?.uppercase() }
                        .joinToString("").ifEmpty { "K" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            Spacer(Modifier.width(KinetySpacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.userName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (uiState.userEmail.isNotBlank()) {
                    Text(
                        text = uiState.userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(KinetySpacing.xs))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
                ) {
                    val success = LocalKinetySemantic.current.success
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(success.copy(alpha = 0.16f))
                            .padding(horizontal = KinetySpacing.sm, vertical = KinetySpacing.xxs)
                    ) {
                        Text(
                            text = "KINETY CLOUD",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = KinetyMono),
                            color = success
                        )
                    }
                    if (uiState.activeWorkspace != null) {
                        Text(
                            text = uiState.activeWorkspace.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSection(
    version: String,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    Column {
        SectionLabel("ACERCA DE")
        Spacer(Modifier.height(KinetySpacing.sm))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(KinetyRadius.card)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = KinetySpacing.touchTarget)
                    .padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.md)
                    .semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Versión", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    text = version.ifBlank { "—" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = KinetyMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinkRow("Términos de uso", onOpenTerms)
            LinkRow("Política de privacidad", onOpenPrivacy)
        }
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Abrir en el navegador", role = Role.Button, onClick = onClick)
            .heightIn(min = KinetySpacing.touchTarget)
            .padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        Icon(
            Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
