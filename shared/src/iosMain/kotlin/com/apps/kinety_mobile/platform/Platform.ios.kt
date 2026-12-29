package com.apps.kinety_mobile.platform

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.apps.kinety_mobile.data.local.KinetyDatabaseHelper
import com.apps.kinety_mobile.di.PlatformServices
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_get_main_queue

actual val platformName: String = "iOS"

actual fun logInfo(tag: String, message: String) {
    NSLog("[%@] %@", tag, message)
}

actual fun logWarn(tag: String, message: String) {
    NSLog("[%@] AVISO: %@", tag, message)
}

/** Conexión a internet con NWPathMonitor (framework Network de Apple). */
class IosConnectivityMonitor : ConnectivityMonitor {
    private val _isOnlineFlow = MutableStateFlow(true)
    override val isOnlineFlow: StateFlow<Boolean> = _isOnlineFlow.asStateFlow()

    private val monitor = nw_path_monitor_create()

    init {
        nw_path_monitor_set_update_handler(monitor) { path ->
            _isOnlineFlow.value = nw_path_get_status(path) == nw_path_status_satisfied
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
    }

    override fun isOnlineNow(): Boolean = _isOnlineFlow.value
}

/** Servicios de iOS: datos en Application Support (no visibles para el usuario ni en Archivos). */
@OptIn(ExperimentalForeignApi::class)
class IosPlatformServices : PlatformServices {
    private val supportDir: String by lazy {
        val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
            .firstOrNull() as? String
            ?: error("No se encontró la carpeta Application Support")
        val dir = "$base/Kinety"
        NSFileManager.defaultManager.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
        dir
    }

    override val databaseDriver: SQLiteDriver = BundledSQLiteDriver()

    override val databasePath: String get() = "$supportDir/${KinetyDatabaseHelper.DATABASE_NAME}"

    override val dataStorePath: String get() = "$supportDir/kinety_session.preferences_pb"

    override val connectivityMonitor: ConnectivityMonitor by lazy { IosConnectivityMonitor() }

    override val notificationBridge: PlatformNotificationBridge by lazy { IosNotificationBridge() }
}
