package com.apps.kinety_mobile.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.sqlite.SQLiteDriver
import com.apps.kinety_mobile.data.local.KinetyDatabaseHelper
import com.apps.kinety_mobile.data.local.UserSessionManager
import com.apps.kinety_mobile.data.repository.DefaultKinetyRepository
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.platform.ConnectivityMonitor
import com.apps.kinety_mobile.platform.NoOpNotificationBridge
import com.apps.kinety_mobile.platform.PlatformNotificationBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.Path.Companion.toPath

/** Lo que cada plataforma aporta: dónde guardar los datos y cómo saber si hay internet. */
interface PlatformServices {
    val databaseDriver: SQLiteDriver
    /** Ruta del archivo SQLite `kinety_mobile.db`. */
    val databasePath: String
    /** Ruta del archivo de preferencias `kinety_session.preferences_pb`. */
    val dataStorePath: String
    val connectivityMonitor: ConnectivityMonitor
    val notificationBridge: PlatformNotificationBridge
        get() = NoOpNotificationBridge
}

/**
 * Manual Dependency Injection container for Kinety Mobile.
 * Centralizes dependency creation so ViewModels never instantiate repositories directly.
 */
interface AppContainer {
    val kinetyRepository: KinetyRepository
}

class DefaultAppContainer(private val platform: PlatformServices) : AppContainer {

    private val databaseHelper: KinetyDatabaseHelper by lazy {
        KinetyDatabaseHelper(platform.databaseDriver, platform.databasePath)
    }

    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.createWithPath(produceFile = { platform.dataStorePath.toPath() })
    }

    private val sessionManager: UserSessionManager by lazy {
        UserSessionManager(dataStore)
    }

    override val kinetyRepository: KinetyRepository by lazy {
        DefaultKinetyRepository(
            dbHelper = databaseHelper,
            sessionManager = sessionManager,
            connectivityMonitor = platform.connectivityMonitor,
            notificationBridge = platform.notificationBridge,
            ioDispatcher = Dispatchers.IO
        )
    }
}

/** Contenedor de la app, creado una vez al arrancar por Android (Application) o iOS (MainViewController). */
object KinetyGraph {
    private var _container: AppContainer? = null

    val container: AppContainer
        get() = checkNotNull(_container) { "KinetyGraph.init() no se llamó al arrancar la app" }

    fun init(platform: PlatformServices) {
        if (_container == null) _container = DefaultAppContainer(platform)
    }
}
