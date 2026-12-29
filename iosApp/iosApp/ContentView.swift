import SwiftUI
import UIKit
import Shared

/// Muestra la app de Compose Multiplatform (código compartido con Android).
struct ContentView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let info = Bundle.main.infoDictionary ?? [:]
        let env = ProcessInfo.processInfo.environment
        let plistApiUrl = (info["KinetyApiUrl"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let plistClerkKey = (info["ClerkPublishableKey"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let apiUrl = plistApiUrl.isEmpty ? (env["KINETY_API_URL"] ?? "") : plistApiUrl
        let clerkKey = plistClerkKey.isEmpty ? (env["CLERK_PUBLISHABLE_KEY"] ?? "") : plistClerkKey
        let appVersion = info["CFBundleShortVersionString"] as? String ?? ""
        return MainViewControllerKt.MainViewController(apiUrl: apiUrl, clerkPublishableKey: clerkKey, appVersion: appVersion)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
