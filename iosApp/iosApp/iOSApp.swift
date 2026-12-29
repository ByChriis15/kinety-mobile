import BackgroundTasks
import SwiftUI
import UIKit
import WidgetKit
import Shared

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        // Registra el motor WebRTC nativo (Metal + SwiftPM WebRTC), WidgetKit y el sync de notificaciones en background.
        IosRtcRegistry.shared.factory = SwiftWebRtcEngineFactory()
        IosWidgetSync.shared.onReloadTimelines = {
            WidgetCenter.shared.reloadAllTimelines()
        }
        IosNotificationBridge.companion.onScheduleBackgroundSync = {
            BackgroundNotificationSync.schedule()
        }
        IosNotificationBridge.companion.onCancelBackgroundSync = {
            BackgroundNotificationSync.cancel()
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

/// Sincronización periódica de notificaciones en segundo plano con BGAppRefreshTask (sin Firebase).
enum BackgroundNotificationSync {
    static let taskIdentifier = "com.seally.kinety.notifications.sync"
    private static let intervalSeconds: TimeInterval = 15 * 60

    static func register() {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: taskIdentifier, using: nil) { task in
            guard let refreshTask = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            handle(refreshTask)
        }
    }

    static func schedule() {
        let request = BGAppRefreshTaskRequest(identifier: taskIdentifier)
        request.earliestBeginDate = Date(timeIntervalSinceNow: intervalSeconds)
        try? BGTaskScheduler.shared.submit(request)
    }

    static func cancel() {
        BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: taskIdentifier)
    }

    private static func handle(_ task: BGAppRefreshTask) {
        // Programa el siguiente ciclo antes de ejecutar este.
        schedule()

        var finished = false
        let finish: (Bool) -> Void = { success in
            guard !finished else { return }
            finished = true
            task.setTaskCompleted(success: success)
        }

        task.expirationHandler = {
            finish(false)
        }

        let info = Bundle.main.infoDictionary ?? [:]
        let env = ProcessInfo.processInfo.environment
        let plistApiUrl = (info["KinetyApiUrl"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let plistClerkKey = (info["ClerkPublishableKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let apiUrl = plistApiUrl.isEmpty ? (env["KINETY_API_URL"] ?? "") : plistApiUrl
        let clerkKey = plistClerkKey.isEmpty ? (env["CLERK_PUBLISHABLE_KEY"] ?? "") : plistClerkKey
        let appVersion = info["CFBundleShortVersionString"] as? String ?? ""

        MainViewControllerKt.syncNotificationsInBackground(
            apiUrl: apiUrl,
            clerkPublishableKey: clerkKey,
            appVersion: appVersion
        ) { success in
            finish(success.boolValue)
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        BackgroundNotificationSync.register()
        return true
    }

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

    func sceneDidEnterBackground(_ scene: UIScene) {
        BackgroundNotificationSync.schedule()
    }
}
