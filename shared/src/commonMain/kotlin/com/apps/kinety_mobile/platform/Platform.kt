package com.apps.kinety_mobile.platform

import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Clock
import kotlin.uuid.Uuid

/** Configuración que inyecta cada plataforma al arrancar (Android: BuildConfig; iOS: Info.plist). */
object AppConfig {
    var apiUrl: String = ""
    var clerkPublishableKey: String = ""

    /** Versión visible de la app (Android: versionName; iOS: CFBundleShortVersionString). */
    var appVersion: String = ""

    fun init(apiUrl: String, clerkPublishableKey: String) {
        val resolvedApi = apiUrl.trim().ifBlank { BuildEnvDefaults.KINETY_API_URL }
        val resolvedClerk = clerkPublishableKey.trim().ifBlank { BuildEnvDefaults.CLERK_PUBLISHABLE_KEY }
        this.apiUrl = resolvedApi.removeSuffix("/")
        this.clerkPublishableKey = resolvedClerk
    }
}

/** Reemplazo común de `System.currentTimeMillis()`. */
fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** Reemplazo común de `UUID.randomUUID().toString()`. */
fun randomUuid(): String = Uuid.random().toString()

/** Estado de la conexión a internet, observado con la API de cada sistema. */
interface ConnectivityMonitor {
    val isOnlineFlow: StateFlow<Boolean>
    fun isOnlineNow(): Boolean
}

/** Nombre del sistema, para mensajes o registros. */
expect val platformName: String

/** Registro técnico; en Android va a Logcat y en iOS a la consola. */
expect fun logInfo(tag: String, message: String)
expect fun logWarn(tag: String, message: String)
