import SwiftUI
import Shared

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                .ignoresSafeArea()
                // Vuelta del inicio de sesión con Google o GitHub: kinety://oauth-callback?...
                .onOpenURL { url in
                    _ = MainViewControllerKt.handleOpenUrl(url: url.absoluteString)
                }
        }
    }
}
