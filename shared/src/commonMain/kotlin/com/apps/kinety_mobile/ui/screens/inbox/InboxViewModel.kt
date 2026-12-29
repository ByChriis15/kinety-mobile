package com.apps.kinety_mobile.ui.screens.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.platform.nowMillis
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InboxUiState(
    val filteredNotifications: List<KinetyNotification> = emptyList(),
    val unreadCount: Int = 0,
    val authMode: AuthMode = AuthMode.LOCAL,
    val selectedTab: String = "all",
    val isSyncing: Boolean = false,
    /** true hasta que llega la primera respuesta y no hay nada guardado que mostrar. */
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    val error: String? = null
)

/** Acción aplicada al instante en pantalla y confirmada al servidor cuando se cierra el aviso «Deshacer». */
private sealed interface PendingChange {
    data class Archive(val ids: Set<String>, val archived: Boolean) : PendingChange
    data class MarkRead(val ids: Set<String>) : PendingChange
}

/** Aviso con «Deshacer» que la pantalla debe mostrar. [id] identifica la acción para deshacerla o confirmarla. */
data class InboxUndoEvent(val id: Long, val message: String)

class InboxViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow("all")
    private val loadedFlow = MutableStateFlow(false)
    private val lastUpdatedFlow = MutableStateFlow<Long?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val pendingFlow = MutableStateFlow<Map<Long, PendingChange>>(emptyMap())
    private var nextId = 1L
    private val resolved = mutableSetOf<Long>()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _undoEvents = MutableSharedFlow<InboxUndoEvent>(extraBufferCapacity = 8)
    val undoEvents: SharedFlow<InboxUndoEvent> = _undoEvents.asSharedFlow()

    /** Notificaciones con las acciones pendientes ya aplicadas. */
    private val visibleNotifications = combine(
        repository.notificationsFlow,
        pendingFlow
    ) { notifications, pending -> applyPending(notifications, pending.values) }

    private val connection = combine(
        repository.isOnlineFlow,
        loadedFlow,
        lastUpdatedFlow,
        errorFlow
    ) { online, loaded, lastUpdated, error -> ConnectionSnapshot(online, loaded, lastUpdated, error) }

    val uiState: StateFlow<InboxUiState> = combine(
        visibleNotifications,
        repository.authModeFlow,
        selectedTabFlow,
        repository.isSyncingFlow,
        connection
    ) { notifications, authMode, selectedTab, isSyncing, conn ->
        val filtered = when (selectedTab) {
            "unread" -> notifications.filter { !it.read && !it.archived }
            "archived" -> notifications.filter { it.archived }
            else -> notifications.filter { !it.archived }
        }
        InboxUiState(
            filteredNotifications = filtered,
            unreadCount = notifications.count { !it.read && !it.archived },
            authMode = authMode,
            selectedTab = selectedTab,
            isSyncing = isSyncing,
            isLoading = !conn.loaded && notifications.isEmpty(),
            isOffline = !conn.online,
            lastUpdatedMillis = conn.lastUpdated,
            error = conn.error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState()
    )

    init {
        // Lo guardado se muestra de inmediato (notificationsFlow); esto lo actualiza en segundo plano.
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        try {
            repository.refreshNotifications()
            errorFlow.value = null
            if (repository.isOnlineFlow.value) lastUpdatedFlow.value = nowMillis()
        } catch (e: Exception) {
            errorFlow.value = e.message ?: "No se pudo cargar el Inbox"
        } finally {
            loadedFlow.value = true
        }
    }

    fun selectTab(tab: String) {
        selectedTabFlow.value = tab
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    /** Marca como leída al abrirla (sin «Deshacer»: abrir ya es la intención). */
    fun markRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markReadWithUndo(id: String) {
        val current = repository.notificationsFlow.value.firstOrNull { it.id == id } ?: return
        if (current.read) return
        queue(PendingChange.MarkRead(setOf(id)), "Marcada como leída")
    }

    fun markAllReadWithUndo() {
        val ids = repository.notificationsFlow.value.filter { !it.read && !it.archived }.map { it.id }.toSet()
        if (ids.isEmpty()) return
        val label = if (ids.size == 1) "1 notificación marcada como leída" else "${ids.size} notificaciones marcadas como leídas"
        queue(PendingChange.MarkRead(ids), label)
    }

    fun archiveWithUndo(id: String, archive: Boolean) {
        queue(
            PendingChange.Archive(setOf(id), archive),
            if (archive) "Notificación archivada" else "Notificación desarchivada"
        )
    }

    /** La persona tocó «Deshacer»: se descarta la acción sin avisar al servidor. */
    fun undo(id: Long) {
        if (!resolved.add(id)) return
        pendingFlow.update { it - id }
    }

    /** El aviso se cerró sin deshacer: se confirma en el servidor y se verifica el resultado. */
    fun commit(id: Long) {
        if (!resolved.add(id)) return
        val change = pendingFlow.value[id] ?: return
        viewModelScope.launch {
            when (change) {
                is PendingChange.Archive -> change.ids.forEach { repository.archiveNotification(it, change.archived) }
                is PendingChange.MarkRead -> {
                    if (change.ids.size > 1 && change.ids.size >= repository.notificationsFlow.value.count { !it.read && !it.archived }) {
                        repository.markAllNotificationsRead()
                    } else {
                        change.ids.forEach { repository.markNotificationRead(it) }
                    }
                }
            }
            // El repositorio ya dejó el cambio guardado; el cambio local pendiente deja de hacer falta.
            pendingFlow.update { it - id }
            verifyWithServer(change)
        }
    }

    /** Con red, vuelve a pedir el Inbox: si el servidor no aceptó el cambio, se ve revertido con un aviso. */
    private suspend fun verifyWithServer(change: PendingChange) {
        if (!repository.isOnlineFlow.value) return
        runCatching { repository.refreshNotifications() }
        val current = repository.notificationsFlow.value.associateBy { it.id }
        val failed = when (change) {
            is PendingChange.Archive -> change.ids.any { current[it]?.archived == !change.archived }
            is PendingChange.MarkRead -> change.ids.any { current[it]?.read == false }
        }
        if (failed) _snackbarMessages.emit("No se pudo guardar el cambio. Volvimos a como estaba.")
    }

    private fun queue(change: PendingChange, message: String) {
        val id = nextId++
        pendingFlow.update { it + (id to change) }
        _undoEvents.tryEmit(InboxUndoEvent(id, message))
    }

    private class ConnectionSnapshot(
        val online: Boolean,
        val loaded: Boolean,
        val lastUpdated: Long?,
        val error: String?
    )
}

private fun applyPending(
    notifications: List<KinetyNotification>,
    changes: Collection<Any>
): List<KinetyNotification> {
    if (changes.isEmpty()) return notifications
    var result = notifications
    for (change in changes) {
        result = when (change) {
            is PendingChange.Archive -> result.map { if (it.id in change.ids) it.copy(archived = change.archived) else it }
            is PendingChange.MarkRead -> result.map { if (it.id in change.ids) it.copy(read = true) else it }
            else -> result
        }
    }
    return result
}
