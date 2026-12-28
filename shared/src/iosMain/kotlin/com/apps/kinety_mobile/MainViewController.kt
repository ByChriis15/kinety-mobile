package com.apps.kinety_mobile

import androidx.compose.ui.window.ComposeUIViewController
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.AppConfig
import com.apps.kinety_mobile.platform.IosNotificationBridge
import com.apps.kinety_mobile.platform.IosPlatformServices
import com.apps.kinety_mobile.platform.IosWidgetSync
import com.apps.kinety_mobile.platform.SyncHooks
import platform.UIKit.UIViewController

/**
 * Punto de entrada para Swift: `MainViewControllerKt.MainViewController(apiUrl:clerkPublishableKey:appVersion:)`.
 * Los valores vienen del Info.plist, que Codemagic llena con las variables del grupo `kinety_env`.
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
