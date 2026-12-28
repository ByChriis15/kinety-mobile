import SwiftUI
import UIKit
import WidgetKit
import Shared

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        // Registra el motor WebRTC nativo (Metal + SwiftPM WebRTC) y la recarga del WidgetKit.
        IosRtcRegistry.shared.factory = SwiftWebRtcEngineFactory()
        IosWidgetSync.shared.onReloadTimelines = {
            WidgetCenter.shared.reloadAllTimelines()
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .ignoresSafeArea()
                // Vuelta del inicio de sesión (kinety://oauth-callback?...) y enlaces profundos (kinety://app/...).
                .onOpenURL { url in
                    _ = MainViewControllerKt.handleOpenUrl(url: url.absoluteString)
                }
        }
    }
}

/// Atajos del ícono (pulsación larga): cada uno lleva en `userInfo["url"]` un enlace `kinety://app/...`
/// que se entrega al mismo canal de enlaces profundos que usa Android.
enum ShortcutRouter {
    @discardableResult
    static func handle(_ item: UIApplicationShortcutItem) -> Bool {
        guard let url = item.userInfo?["url"] as? String else { return false }
        return MainViewControllerKt.handleOpenUrl(url: url)
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        // Arranque en frío desde un atajo: el enlace queda en cola hasta que la app esté lista.
        if let item = options.shortcutItem {
            ShortcutRouter.handle(item)
        }
        let configuration = UISceneConfiguration(name: nil, sessionRole: connectingSceneSession.role)
        configuration.delegateClass = SceneDelegate.self
        return configuration
    }
}

final class SceneDelegate: NSObject, UIWindowSceneDelegate {
    // App ya abierta o en segundo plano.
    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor shortcutItem: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        completionHandler(ShortcutRouter.handle(shortcutItem))
    }
}
