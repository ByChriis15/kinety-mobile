package com.apps.kinety_mobile

import io.ktor.http.decodeURLPart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** Destino al que lleva un enlace profundo (`kinety://app/...` o un enlace web de Kinety). */
sealed interface DeepLink {
    data class Issue(val id: String, val notificationId: String? = null) : DeepLink

    /** [idOrKey] es el id del proyecto, o su clave (`KIN`) cuando viene de una URL web. */
    data class Project(val idOrKey: String, val workspaceSlug: String? = null) : DeepLink
    data class Ticket(val id: String, val notificationId: String? = null) : DeepLink

    /** Abre la pantalla de crear issue; con [projectId] ya viene el proyecto elegido. */
    data class NewIssue(val projectId: String? = null) : DeepLink
    data object Carion : DeepLink
    data class Inbox(val notificationId: String? = null) : DeepLink
}

/**
 * Cola de enlaces profundos por proceso. Android la alimenta desde MainActivity (intent.data) e iOS
 * desde `onOpenURL` y los atajos del ícono. Cada enlace se entrega una sola vez; si llega antes de que
 * la pantalla principal esté lista (arranque en frío) queda esperando.
 */
object DeepLinkBus {
    const val SCHEME = "kinety"
    const val HOST = "app"

    /** Dominios web de Kinety cuyos enlaces abre la app. */
    val WEB_HOSTS = setOf("kinety.app", "www.kinety.app")

    private val channel = Channel<DeepLink>(Channel.UNLIMITED)

    /** Enlaces pendientes, en orden. Un único consumidor (KinetyApp). */
    val events: Flow<DeepLink> = channel.receiveAsFlow()

    /** Interpreta [uri] y lo encola. Devuelve true si era un enlace que Kinety entiende. */
    fun emit(uri: String): Boolean {
        val link = parse(uri) ?: return false
        return channel.trySend(link).isSuccess
    }

    fun emit(link: DeepLink) {
        channel.trySend(link)
    }

    /** Convierte una URL en su destino, o null si no es un enlace de Kinety soportado. */
    fun parse(uri: String): DeepLink? {
        val raw = uri.trim()
        val schemeEnd = raw.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = raw.substring(0, schemeEnd).lowercase()
        val rest = raw.substring(schemeEnd + 3).substringBefore('#')
        val pathPart = rest.substringBefore('?')
        val query = parseQuery(rest.substringAfter('?', ""))
        val host = pathPart.substringBefore('/').lowercase()
        val segments = pathPart.substringAfter('/', "")
            .split('/')
            .filter { it.isNotBlank() }
            .map { it.decodeURLPart() }

        return when (scheme) {
            SCHEME -> when (host) {
                HOST -> parseApp(segments, query)
                "issue" -> segments.firstOrNull()?.let { DeepLink.Issue(it, query["notificationId"]) }
                "ticket" -> segments.firstOrNull()?.let { DeepLink.Ticket(it, query["notificationId"]) }
                "inbox" -> DeepLink.Inbox(query["notificationId"])
                else -> null
            }
            "https", "http" -> if (host in WEB_HOSTS) parseWeb(segments, query) else null
            else -> null
        }
    }

    private fun parseApp(segments: List<String>, query: Map<String, String>): DeepLink? {
        val first = segments.firstOrNull()?.lowercase() ?: return null
        val id = segments.getOrNull(1)
        val notifId = query["notificationId"]?.takeIf { it.isNotBlank() }
        return when (first) {
            "issue" -> id?.let { DeepLink.Issue(it, notifId) }
            "project" -> id?.let { DeepLink.Project(it) }
            "ticket" -> id?.let { DeepLink.Ticket(it, notifId) }
            "new-issue" -> DeepLink.NewIssue(query["project"]?.takeIf { it.isNotBlank() })
            "carion" -> DeepLink.Carion
            "inbox" -> DeepLink.Inbox(notifId)
            else -> null
        }
    }

    /**
     * Rutas web (`/{espacio}/project/{clave}`, `/{espacio}/issues?issue={id}`, `/{espacio}/inbox`,
     * `/{espacio}/carion`). Las rutas del espacio de trabajo siempre empiezan por su slug.
     */
    private fun parseWeb(segments: List<String>, query: Map<String, String>): DeepLink? {
        if (segments.size < 2) return null
        val slug = segments[0]
        if (slug.lowercase() in RESERVED_WEB_SEGMENTS) return null
        return when (segments[1].lowercase()) {
            "project", "projects" -> segments.getOrNull(2)?.let { DeepLink.Project(it, slug) }
            "issues", "workspace" -> query["issue"]?.takeIf { it.isNotBlank() }?.let { DeepLink.Issue(it) }
            "inbox", "notifications" -> DeepLink.Inbox()
            "carion" -> DeepLink.Carion
            else -> null
        }
    }

    private fun parseQuery(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split('&').mapNotNull { pair ->
            val key = pair.substringBefore('=').takeIf { it.isNotBlank() } ?: return@mapNotNull null
            key.decodeURLPart() to pair.substringAfter('=', "").decodeURLPart()
        }.toMap()
    }

    /** Primeros segmentos de la web que no son espacios de trabajo (igual que RESERVED_ROOT_SEGMENTS). */
    private val RESERVED_WEB_SEGMENTS = setOf(
        "app", "login", "privacy", "privacidad", "terms", "terminos", "legal", "showcase",
        "admin", "api", "health", "assets", "redeem", "canjear"
    )
}
