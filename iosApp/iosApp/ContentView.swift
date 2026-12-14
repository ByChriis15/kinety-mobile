import SwiftUI
import UIKit
import Shared

/// Muestra la app de Compose Multiplatform (código compartido con Android).
struct ContentView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let info = Bundle.main.infoDictionary ?? [:]
        let apiUrl = info["KinetyApiUrl"] as? String ?? ""
        let clerkKey = info["ClerkPublishableKey"] as? String ?? ""
        let appVersion = info["CFBundleShortVersionString"] as? String ?? ""
        return MainViewControllerKt.MainViewController(apiUrl: apiUrl, clerkPublishableKey: clerkKey, appVersion: appVersion)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
