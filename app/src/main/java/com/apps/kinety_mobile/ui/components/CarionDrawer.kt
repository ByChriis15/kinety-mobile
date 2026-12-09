package com.apps.kinety_mobile.ui.components

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.data.model.AIAction
import com.apps.kinety_mobile.data.model.AgentChat
import com.apps.kinety_mobile.ui.components.markdown.CarionMarkdownText
import com.apps.kinety_mobile.ui.theme.StatusBusyAmber
import com.apps.kinety_mobile.ui.theme.StatusOnlineEmerald

private data class CarionSkill(
    val command: String,
    val title: String,
    val description: String,
    val category: String,
    val template: String,
    val isHelp: Boolean = false
)

private val CARION_MOBILE_SKILLS = listOf(
    CarionSkill("/crear-issue", "Crear Issue", "Crea una tarea o bug con prioridad, módulo y asignación.", "Issues", "Crea una issue titulada: "),
    CarionSkill("/mejorar-issue", "Mejorar Issue en foco", "Agrega contexto técnico, pasos y criterios de aceptación a la issue abierta.", "Issues", "Mejora la issue activa agregando contexto técnico, pasos para reproducir y criterios de aceptación."),
    CarionSkill("/adjuntar-imagen", "Adjuntar Imagen a Issue", "Adjunta las imágenes enviadas como evidencia oficial de la issue.", "Visión", "Adjunta las capturas subidas a la issue activa con una descripción del hallazgo."),
    CarionSkill("/buscar", "Buscar en Workspace", "Busca issues, tickets o documentos por palabra clave o filtros.", "General", "Busca en el workspace información sobre: "),
    CarionSkill("/metas", "Consultar Metas", "Revisa el avance porcentual y tareas pendientes de las metas.", "Metas", "Revisa el progreso de las metas activas y resume el avance."),
    CarionSkill("/crear-meta", "Crear Meta / Hito", "Define un nuevo milestone con fecha objetivo en el proyecto.", "Metas", "Crea una nueva meta llamada: "),
    CarionSkill("/modulos", "Gestionar Módulos", "Crea o actualiza módulos de un proyecto.", "Proyectos", "Crea un módulo en el proyecto actual llamado: "),
    CarionSkill("/notificaciones", "Marcar Notificaciones Leídas", "Limpia tu bandeja de notificaciones sin leer.", "Inbox", "Marca todas mis notificaciones como leídas."),
    CarionSkill("/ayuda", "Capacidades y Protecciones", "Muestra todo lo que Carion AI puede hacer y cómo te protege.", "General", "", isHelp = true)
)

/**
 * Full-featured Carion AI Bottom Drawer with Tool Approval cards, Auto/Seguro protection toggle,
 * M-005 Trash Restore, RBAC Rejection transparency, Slash Skills menu, Image Vision (up to 3),
 * Chat History switcher, and direct Issue deep-links.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CarionDrawer(
    actions: List<AIAction>,
    chats: List<AgentChat>,
    activeChatId: String?,
    agentBusy: Boolean,
    agentAutoMode: Boolean,
    activeWorkspaceName: String?,
    promptInput: String,
    attachedImagesCount: Int,
    errorMessage: String?,
    onPromptChange: (String) -> Unit,
    onAttachImage: (String) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onSendPrompt: () -> Unit,
    onSelectSuggestion: (String) -> Unit,
    onConfirmAction: (String) -> Unit,
    onCancelAction: (String) -> Unit,
    onRestoreAction: (String) -> Unit,
    onRateAction: (String, Int) -> Unit,
    onToggleAutoMode: () -> Unit,
    onSelectChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onNewChat: () -> Unit,
    onOpenIssue: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val hasPendingAction = actions.any { it.status == "preview" }
    var showChatHistory by remember { mutableStateOf(false) }
    var showSkillsSheet by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "image/jpeg"
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty() && bytes.size <= 6 * 1024 * 1024) {
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    onAttachImage("data:$mime;base64,$b64")
                }
            }
        }
    }

    val slashFilter = if (promptInput.startsWith("/")) promptInput.removePrefix("/").trim() else null
    val showSlashMenu = showSkillsSheet || slashFilter != null
    val filteredSkills = remember(slashFilter) {
        val q = slashFilter.orEmpty().lowercase()
        if (q.isBlank()) CARION_MOBILE_SKILLS
        else CARION_MOBILE_SKILLS.filter {
            it.command.contains(q, ignoreCase = true) ||
                it.title.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    LaunchedEffect(actions.size) {
        if (actions.isNotEmpty()) {
            listState.animateScrollToItem(actions.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        KinetyFoxLogo(
                            linesColor = MaterialTheme.colorScheme.primary,
                            facetsColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Carion AI",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            // Safe / Auto mode toggle chip
                            val modeColor = if (agentAutoMode) StatusBusyAmber else StatusOnlineEmerald
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(modeColor.copy(alpha = 0.16f))
                                    .border(1.dp, modeColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .clickable(enabled = !agentBusy, onClick = onToggleAutoMode)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (agentAutoMode) Icons.Default.Bolt else Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = modeColor,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (agentAutoMode) "AUTO" else "SEGURO",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = modeColor
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val dotColor = when {
                                agentBusy -> StatusBusyAmber
                                hasPendingAction -> MaterialTheme.colorScheme.primary
                                else -> StatusOnlineEmerald
                            }
                            val statusText = when {
                                agentBusy -> "Carion pensando…"
                                hasPendingAction -> "Esperando tu confirmación"
                                else -> "Listo • ${activeWorkspaceName ?: "Workspace"}"
                            }
                            Box(modifier = Modifier.size(6.5.dp).clip(CircleShape).background(dotColor))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = statusText,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { showChatHistory = !showChatHistory }) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Historial de chats",
                            tint = if (showChatHistory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onNewChat) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = "Nuevo chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Collapsible Chat History Bar
            if (showChatHistory && chats.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(chats, key = { it.id }) { chat ->
                        val isSelected = chat.id == activeChatId
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    onSelectChat(chat.id)
                                    showChatHistory = false
                                }
                                .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = chat.title.take(24),
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onDeleteChat(chat.id) },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Eliminar chat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Conversation Body
            if (actions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    KinetyFoxLogo(
                        linesColor = MaterialTheme.colorScheme.primary,
                        facetsColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "¿En qué te ayudo hoy?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = if (agentAutoMode) {
                            "Modo Auto activo: ejecuto cambios seguros directo; las eliminaciones siempre piden confirmación."
                        } else {
                            "Modo Seguro activo: te mostraré cada acción antes de ejecutarla y respetaré tus permisos."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val suggestions = listOf(
                        "Dame un resumen de mis issues pendientes y urgentes",
                        "Crea una issue en mi proyecto actual y asígnamela",
                        "Revisa el progreso de las metas activas",
                        "Marca mis notificaciones como leídas"
                    )
                    suggestions.forEach { suggestion ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .clickable(enabled = !agentBusy) { onSelectSuggestion(suggestion) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = suggestion,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { showHelpDialog = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver todas las herramientas y protecciones", fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(actions, key = { it.id }) { action ->
                        CarionActionItem(
                            action = action,
                            busy = agentBusy,
                            onConfirm = { onConfirmAction(action.id) },
                            onCancel = { onCancelAction(action.id) },
                            onRestore = { onRestoreAction(action.id) },
                            onRate = { rating -> onRateAction(action.id, rating) },
                            onSelectClarification = { opt -> onSelectSuggestion(opt) },
                            onOpenIssue = onOpenIssue
                        )
                    }
                }
            }

            // Slash Skills Menu Popover (above input bar)
            if (showSlashMenu) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HABILIDADES DE CARION (/)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                showSkillsSheet = false
                                if (promptInput.startsWith("/")) onPromptChange("")
                            },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                    filteredSkills.forEach { skill ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    showSkillsSheet = false
                                    if (skill.isHelp) {
                                        if (promptInput.startsWith("/")) onPromptChange("")
                                        showHelpDialog = true
                                    } else {
                                        onPromptChange(skill.template)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = skill.command,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = skill.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = skill.description,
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

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Attached Images Strip
            if (attachedImagesCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(attachedImagesCount) { idx ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Imagen ${idx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Quitar imagen",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onRemoveImage(idx) }
                            )
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showSkillsSheet = !showSkillsSheet },
                    enabled = !agentBusy,
                    modifier = Modifier.size(36.dp)
                ) {
                    Text(
                        text = "/",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = if (showSlashMenu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    enabled = !agentBusy && attachedImagesCount < 3,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Adjuntar imagen",
                        tint = if (attachedImagesCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                OutlinedTextField(
                    value = promptInput,
                    onValueChange = onPromptChange,
                    placeholder = { Text("Escribe a Carion o usa /…", fontSize = 13.sp) },
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    enabled = !agentBusy
                )

                Spacer(modifier = Modifier.width(6.dp))

                val canSend = (promptInput.isNotBlank() || attachedImagesCount > 0) && !agentBusy
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable(enabled = canSend) {
                            showSkillsSheet = false
                            onSendPrompt()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (agentBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar",
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Herramientas y Protecciones de Carion AI", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "QUÉ PUEDE HACER EN MOBILE",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• Issues: buscar, detallar, crear, actualizar, cambiar estado, asignar, comentar, adjuntar imágenes, mover y eliminar.\n" +
                            "• Proyectos y Módulos: consultar resúmenes, crear/editar proyectos, módulos y miembros.\n" +
                            "• Metas (Goals): listar progreso, crear/actualizar metas y vincular issues.\n" +
                            "• Notificaciones: marcar leídas desde el chat.\n" +
                            "• Visión: envía hasta 3 capturas para analizarlas o adjuntarlas.\n" +
                            "• Contexto activo: Carion detecta el proyecto o issue que tienes abierto.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "PROTECCIONES ACTIVAS",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusOnlineEmerald
                    )
                    Text(
                        text = "• Modo Seguro (por defecto): toda acción de escritura muestra una tarjeta de aprobación (Confirmar / Cancelar).\n" +
                            "• Permisos RBAC: Carion respeta exactamente los permisos de tu rol en el workspace y proyecto.\n" +
                            "• Papelera 30 días (Restaurar): cualquier eliminación ejecutada puede deshacerse con 1 toque.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Entendido") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarionActionItem(
    action: AIAction,
    busy: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onRestore: () -> Unit,
    onRate: (Int) -> Unit,
    onSelectClarification: (String) -> Unit,
    onOpenIssue: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // User prompt bubble
        if (action.prompt.isNotBlank() || action.attachedImagesCount > 0) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (action.attachedImagesCount > 0) {
                        Text(
                            text = "📷 ${action.attachedImagesCount} imagen(es) adjunta(s)",
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (action.prompt.isNotBlank()) {
                        Text(
                            text = action.prompt,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }

        // Carion response bubble
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Read trace pills (what Carion consulted)
                if (action.readTrace.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        action.readTrace.distinctBy { it.name }.forEach { rt ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(rt.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Main message (Markdown rendered)
                if (action.message.isNotBlank()) {
                    CarionMarkdownText(
                        markdown = action.message,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.5.sp,
                        lineHeight = 19.5.sp
                    )
                }

                // Auto mode transparency note
                if (action.autoNote.isNotBlank()) {
                    Text(
                        text = "⚡ Modo Auto: ${action.autoNote}",
                        fontSize = 11.sp,
                        color = StatusBusyAmber,
                        fontWeight = FontWeight.Medium
                    )
                }

                // RBAC Rejected actions protection warning
                if (action.rejected.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f))
                            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Protección de permisos",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        action.rejected.forEach { rej ->
                            Text(
                                text = "• ${rej.description.ifBlank { rej.name }}: ${rej.reason}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Clarification quick-reply chips
                if (action.clarificationOptions.isNotEmpty() && action.status != "cancelled") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        action.clarificationOptions.forEach { option ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .clickable(enabled = !busy) { onSelectClarification(option) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(option, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                // Staged Tool Approval Card (Preview Mode)
                if (action.status == "preview") {
                    val isDestructive = action.hasDeletionTool
                    val borderColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isDestructive) MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isDestructive) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Acción destructiva (restaurable 30 días)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        action.toolCalls.forEach { tc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (tc.isDeletion) Icons.Default.Delete else Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = if (tc.isDeletion) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = tc.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (tc.isDeletion) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (tc.detail.isNotBlank()) {
                                        Text(
                                            text = tc.detail,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onConfirm,
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isDestructive) "Confirmar eliminación" else "Confirmar",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            OutlinedButton(
                                onClick = onCancel,
                                enabled = !busy,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Cancelar", fontSize = 12.sp)
                            }
                        }
                    }
                } else if (action.status == "cancelled") {
                    Text(
                        text = "Acción cancelada",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (action.status == "confirmed") {
                    // Execution results list
                    if (action.results.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            action.results.forEach { res ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable(enabled = !res.issueId.isNullOrBlank()) {
                                            res.issueId?.let(onOpenIssue)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${if (res.ok) "✓" else "✕"} ${res.message}",
                                        fontSize = 11.5.sp,
                                        color = if (res.ok) StatusOnlineEmerald else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!res.issueId.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = res.issueCode ?: "Ver",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = "Abrir issue",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (action.action != "answer") {
                        Text(
                            text = "✓ Acción ejecutada",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = StatusOnlineEmerald
                        )
                    }

                    // M-005 Protection: Undo / Restore deleted issues
                    if (action.hasRestorableDeletions) {
                        OutlinedButton(
                            onClick = onRestore,
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restaurar eliminadas", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (action.restorations.isNotEmpty()) {
                        Text(
                            text = "↺ Eliminaciones restauradas correctamente",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusOnlineEmerald
                        )
                    }

                    // Thumbs up / down rating bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onRate(if (action.userRating == 1) 0 else 1) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.ThumbUp,
                                contentDescription = "Útil",
                                tint = if (action.userRating == 1) StatusOnlineEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRate(if (action.userRating == -1) 0 else -1) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.ThumbDown,
                                contentDescription = "No útil",
                                tint = if (action.userRating == -1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
