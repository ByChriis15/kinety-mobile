package com.apps.kinety_mobile

import androidx.compose.ui.window.ComposeUIViewController
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.AppConfig
import com.apps.kinety_mobile.platform.IosPlatformServices
import platform.UIKit.UIViewController

/**
 * Punto de entrada para Swift: `MainViewControllerKt.MainViewController(apiUrl:clerkPublishableKey:)`.
 * Los valores vienen del Info.plist, que Codemagic llena con las variables del grupo `kinety_env`.
 */
fun MainViewController(apiUrl: String, clerkPublishableKey: String): UIViewController {
    AppConfig.init(apiUrl = apiUrl, clerkPublishableKey = clerkPublishableKey)
    CrashReport.install()
    KinetyGraph.init(IosPlatformServices())
    return ComposeUIViewController {
        KinetyApp()
        CrashReportDialog()
    }
}

/** Swift lo llama desde `onOpenURL`; devuelve true si la URL era la vuelta del inicio de sesión. */
fun handleOpenUrl(url: String): Boolean = OAuthCallbackBus.emit(url)
