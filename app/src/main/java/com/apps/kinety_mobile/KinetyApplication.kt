package com.apps.kinety_mobile

import android.app.Application
import androidx.glance.appwidget.updateAll
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.notifications.AndroidNotificationBridge
import com.apps.kinety_mobile.notifications.KinetyNotificationHelper
import com.apps.kinety_mobile.platform.AndroidPlatformServices
import com.apps.kinety_mobile.platform.AppConfig
import com.apps.kinety_mobile.platform.SyncHooks
import com.apps.kinety_mobile.widget.MyIssuesWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Custom Application class: configura el servidor y crea el contenedor de dependencias compartido.
 */
class KinetyApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        AppConfig.init(
            apiUrl = BuildConfig.KINETY_API_URL,
            clerkPublishableKey = BuildConfig.CLERK_PUBLISHABLE_KEY
        )
        AppConfig.appVersion = BuildConfig.VERSION_NAME
        KinetyNotificationHelper.ensureChannels(this)
        KinetyGraph.init(
            AndroidPlatformServices(
                context = this,
                notificationBridge = AndroidNotificationBridge(this)
            )
        )
        // Cada sincronización completa refresca el widget «Mis issues».
        SyncHooks.onSynced = {
            appScope.launch { runCatching { MyIssuesWidget().updateAll(this@KinetyApplication) } }
        }
    }
}
