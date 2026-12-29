package com.apps.kinety_mobile

import androidx.compose.ui.window.ComposeUIViewController
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.AppConfig
import com.apps.kinety_mobile.platform.IosNotificationBridge
import com.apps.kinety_mobile.platform.IosPlatformServices
import com.apps.kinety_mobile.platform.IosWidgetSync
import com.apps.kinety_mobile.platform.SyncHooks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

/**
 * Punto de entrada para Swift: `MainViewControllerKt.MainViewController(apiUrl:clerkPublishableKey:appVersion:)`.
 * Los valores vienen del Info.plist, que Xcode Cloud llena en `iosApp/ci_scripts/ci_post_clone.sh`.
 * [appVersion] es `CFBundleShortVersionString`.
 */
fun MainViewController(apiUrl: String, clerkPublishableKey: String, appVersion: String): UIViewController {
    AppConfig.init(apiUrl = apiUrl, clerkPublishableKey = clerkPublishableKey)
    AppConfig.appVersion = appVersion.trim()
    CrashReport.install()
    IosNotificationBridge.installDelegate()
    KinetyGraph.init(IosPlatformServices())
    SyncHooks.onSynced = {
        IosWidgetSync.syncNow()
    }
    return ComposeUIViewController {
        KinetyApp()
        CrashReportDialog()
    }
}

/**
 * Swift lo llama desde `onOpenURL` y desde los atajos del ícono. Devuelve true si la URL era para Kinety:
 * la vuelta del inicio de sesión (`kinety://oauth-callback`) o un enlace profundo (`kinety://app/...`, kinety.app).
 */
fun handleOpenUrl(url: String): Boolean = OAuthCallbackBus.emit(url) || DeepLinkBus.emit(url)

private val backgroundSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * Sincronización periódica de notificaciones en segundo plano (BGAppRefreshTask en iOS).
 * Inicializa el grafo de forma idempotente por si iOS despierta la app sin abrir la UI.
 */
fun syncNotificationsInBackground(
    apiUrl: String,
    clerkPublishableKey: String,
    appVersion: String,
    onComplete: (Boolean) -> Unit
) {
    AppConfig.init(apiUrl = apiUrl, clerkPublishableKey = clerkPublishableKey)
    AppConfig.appVersion = appVersion.trim()
    IosNotificationBridge.installDelegate()
    KinetyGraph.init(IosPlatformServices())

    backgroundSyncScope.launch {
        val success = runCatching {
            val repo = KinetyGraph.container.kinetyRepository
            val isLoggedIn = repo.isLoggedInFlow.first()
            val enabled = repo.notificationsEnabledFlow.first()
            if (isLoggedIn && enabled) {
                repo.refreshNotifications()
            }
            true
        }.getOrDefault(false)
        onComplete(success)
    }
}
