package com.apps.kinety_mobile.platform

import android.content.Context
import android.util.Log
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.apps.kinety_mobile.data.local.KinetyDatabaseHelper
import com.apps.kinety_mobile.di.PlatformServices

actual val platformName: String = "Android"

actual fun logInfo(tag: String, message: String) {
    Log.i(tag, message)
}

actual fun logWarn(tag: String, message: String) {
    Log.w(tag, message)
}

/**
 * Servicios de Android. Usa las mismas rutas que la app antes de Kotlin Multiplatform
 * (`databases/kinety_mobile.db` y `files/datastore/kinety_session.preferences_pb`),
 * así nadie pierde su sesión ni su caché al actualizar.
 */
class AndroidPlatformServices(
    context: Context,
    override val notificationBridge: PlatformNotificationBridge = NoOpNotificationBridge
) : PlatformServices {
    private val appContext = context.applicationContext

    override val databaseDriver: SQLiteDriver = AndroidSQLiteDriver()

    override val databasePath: String =
        appContext.getDatabasePath(KinetyDatabaseHelper.DATABASE_NAME).also { it.parentFile?.mkdirs() }.absolutePath

    override val dataStorePath: String =
        appContext.filesDir.resolve("datastore/kinety_session.preferences_pb").absolutePath

    override val connectivityMonitor: ConnectivityMonitor by lazy { AndroidConnectivityMonitor(appContext) }

    companion object {
        /** Contexto de la app, para piezas que solo existen en Android (WebRTC). */
        lateinit var appContext: Context
            internal set
    }

    init {
        Companion.appContext = appContext
    }
}
