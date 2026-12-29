package com.apps.kinety_mobile.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apps.kinety_mobile.di.KinetyViewModelFactory
import com.apps.kinety_mobile.platform.PRIVACY_URL
import com.apps.kinety_mobile.platform.TERMS_URL
import com.apps.kinety_mobile.platform.http.KinetyHttp
import com.apps.kinety_mobile.platform.ui.decodeImageBitmap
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
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

private val avatarBitmapCache = mutableMapOf<String, ImageBitmap>()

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
    onConfirmLogout: () -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var themeMenuExpanded by remember { mutableStateOf(false) }
    var languageMenuExpanded by remember { mutableStateOf(false) }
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
                    text = "Configuración",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )

                ProfileCard(uiState)

                // Preferencias (Tema e Idioma, como en Kinety Web)
                Column {
                    SectionLabel("PREFERENCIAS")
                    Spacer(Modifier.height(KinetySpacing.sm))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KinetyRadius.card)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, KinetyRadius.card)
                    ) {
                        // Selector compacto de Tema
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.tap()
                                    themeMenuExpanded = !themeMenuExpanded
                                }
                                .heightIn(min = KinetySpacing.touchTarget)
                                .padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ThemeColorSwatch(mode = uiState.themeMode, size = 22.dp)
                            Spacer(Modifier.width(KinetySpacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Tema",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = uiState.themeMode.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (themeMenuExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (themeMenuExpanded) "Contraer temas" else "Desplegar temas",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = themeMenuExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.35f))
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                AppThemeMode.entries.forEach { mode ->
                                    val isSelected = uiState.themeMode == mode
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .selectable(
                                                selected = isSelected,
                                                role = Role.RadioButton,
                                                onClick = {
                                                    haptics.tap()
                                                    onSelectTheme(mode)
                                                    themeMenuExpanded = false
                                                }
                                            )
                                            .padding(horizontal = KinetySpacing.lg, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ThemeColorSwatch(mode = mode, size = 20.dp)
                                        Spacer(Modifier.width(KinetySpacing.md))
                                        Text(
                                            text = mode.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Seleccionado",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                        // Selector de Idioma (por el momento solo Español)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.tap()
                                    languageMenuExpanded = !languageMenuExpanded
                                }
                                .heightIn(min = KinetySpacing.touchTarget)
                                .padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(KinetySpacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Idioma",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Español",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (languageMenuExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (languageMenuExpanded) "Contraer idiomas" else "Desplegar idiomas",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = languageMenuExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.35f))
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tap()
                                            languageMenuExpanded = false
                                        }
                                        .padding(horizontal = KinetySpacing.lg, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Español",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Seleccionado",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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

                            if (!hasSystemPermission) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tap()
                                        requestNotificationPermission()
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
                                        text = "Permitir notificaciones",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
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
private fun ThemeColorSwatch(
    mode: AppThemeMode,
    size: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(mode.swatchBg)
            .border(1.5.dp, mode.swatchPrimary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.42f)
                .clip(CircleShape)
                .background(mode.swatchPrimary)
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
    val avatarUrl = uiState.userAvatarUrl
    var avatarBitmap by remember(avatarUrl) {
        mutableStateOf(avatarUrl?.let { avatarBitmapCache[it] })
    }

    LaunchedEffect(avatarUrl) {
        if (!avatarUrl.isNullOrBlank() && avatarBitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val res = KinetyHttp.send("GET", avatarUrl)
                    if (res.code in 200..299 && res.bytes.isNotEmpty()) {
                        decodeImageBitmap(res.bytes)
                    } else null
                }.getOrNull()
            }
            if (loaded != null) {
                avatarBitmapCache[avatarUrl] = loaded
                avatarBitmap = loaded
            }
        }
    }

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
                val bmp = avatarBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Foto de perfil de ${uiState.userName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = uiState.userName.split(" ").take(2)
                            .mapNotNull { it.firstOrNull()?.uppercase() }
                            .joinToString("").ifEmpty { "K" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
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
