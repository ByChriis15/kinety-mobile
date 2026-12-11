package com.apps.kinety_mobile.data.model

enum class ReviewSeverity(val apiValue: String, val label: String) {
    LOW("low", "Baja"),
    MEDIUM("medium", "Media"),
    HIGH("high", "Alta"),
    CRITICAL("critical", "Crítica");

    companion object {
        fun fromApi(value: String?): ReviewSeverity = when (value?.lowercase()?.trim()) {
            "low" -> LOW
            "high" -> HIGH
            "critical" -> CRITICAL
            else -> MEDIUM
        }
    }
}

data class ReviewSessionItem(
    val id: String,
    val tag: String = "elem",
    val selector: String = "",
    val text: String = "",
    val htmlSnippet: String = "",
    val note: String = "",
    val severity: ReviewSeverity = ReviewSeverity.MEDIUM,
    val screenshotUrl: String = "",
    val source: String = "web",
    val createdAt: String = ""
)

data class ReviewSession(
    val id: String,
    val sessionCode: String,
    val appId: String,
    val appName: String = "",
    val workspaceId: String = "",
    val title: String = "Sesión de Revisión en Vivo",
    val status: String = "active",
    val reporterName: String = "",
    val pageUrl: String = "",
    val items: List<ReviewSessionItem> = emptyList(),
    val consolidatedTicketId: String? = null,
    val screenSharing: Boolean = false,
    val activeViewers: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val isActive: Boolean get() = status.equals("active", ignoreCase = true)
    val isFinalized: Boolean get() = status.equals("finalized", ignoreCase = true)
}

data class ReviewIceServerConfig(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null
)

data class ReviewSignalEnvelope(
    val type: String,
    val senderId: String,
    val targetId: String,
    val role: String,
    val name: String,
    val payloadJson: String,
    val activeViewers: Int
)

sealed interface ReviewStreamEvent {
    data class Connected(
        val hostActive: Boolean,
        val hostPeerId: String,
        val viewportWidth: Int,
        val viewportHeight: Int,
        val activeViewers: Int,
        val iceServers: List<ReviewIceServerConfig>
    ) : ReviewStreamEvent

    data class ItemAdded(val item: ReviewSessionItem) : ReviewStreamEvent
    data class ItemRemoved(val itemId: String) : ReviewStreamEvent
    data class SessionFinalized(
        val ticketId: String,
        val publicId: String,
        val sessionCode: String
    ) : ReviewStreamEvent

    data class Signal(val envelope: ReviewSignalEnvelope) : ReviewStreamEvent
}

data class RemoteInspectResult(
    val requestId: String,
    val found: Boolean,
    val tag: String = "",
    val selector: String = "",
    val text: String = "",
    val htmlSnippet: String = "",
    val boundsJson: String? = null
)

data class ReviewSignalResponse(
    val hostActive: Boolean,
    val hostPeerId: String,
    val viewportWidth: Int,
    val viewportHeight: Int,
    val activeViewers: Int,
    val iceServers: List<ReviewIceServerConfig>
)

data class ReviewFinalizeResult(
    val sessionId: String,
    val sessionCode: String,
    val appId: String,
    val ticketId: String,
    val publicId: String,
    val itemCount: Int
)

enum class RtcConnectionState(val label: String) {
    IDLE("Inactivo"),
    WAITING_HOST("Esperando pantalla de PC"),
    CONNECTING("Conectando video..."),
    CONNECTED("En vivo"),
    DISCONNECTED("Reconectando..."),
    FAILED("Sin conexión P2P")
}
