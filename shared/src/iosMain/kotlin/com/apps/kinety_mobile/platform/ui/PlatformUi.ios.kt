package com.apps.kinety_mobile.platform.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.apps.kinety_mobile.OAuthCallbackBus
import com.apps.kinety_mobile.platform.IosNotificationBridge
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun SystemBarsEffect(isDark: Boolean) {
    SideEffect {
        // La barra de estado de iOS toma el estilo de la ventana: texto claro sobre tema oscuro y al revés.
        val style = if (isDark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
        @Suppress("DEPRECATION")
        UIApplication.sharedApplication.windows.forEach { (it as? UIWindow)?.overrideUserInterfaceStyle = style }
    }
}

private class AuthPresentationProvider : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {
    override fun presentationAnchorForWebAuthenticationSession(session: ASWebAuthenticationSession): ASPresentationAnchor {
        @Suppress("DEPRECATION")
        return UIApplication.sharedApplication.keyWindow ?: UIWindow()
    }
}

/** Mantiene viva la sesión mientras el usuario inicia sesión en la hoja de Safari. */
private object AuthSessionHolder {
    val provider = AuthPresentationProvider()
    var session: ASWebAuthenticationSession? = null
}

@Composable
actual fun rememberExternalAuthLauncher(): (url: String) -> Unit = remember {
    { url: String ->
        val nsUrl = NSURL.URLWithString(url)
        if (nsUrl != null) {
            val session = ASWebAuthenticationSession(nsUrl, OAuthCallbackBus.CALLBACK_SCHEME) { callbackUrl, _ ->
                callbackUrl?.absoluteString?.let { OAuthCallbackBus.emit(it) }
                AuthSessionHolder.session = null
            }
            session.presentationContextProvider = AuthSessionHolder.provider
            session.prefersEphemeralWebBrowserSession = false
            AuthSessionHolder.session = session
            session.start()
        }
    }
}

private val MIME_BY_EXTENSION = mapOf(
    "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "gif" to "image/gif",
    "webp" to "image/webp", "heic" to "image/heic", "heif" to "image/heif", "pdf" to "application/pdf",
    "txt" to "text/plain", "csv" to "text/csv", "json" to "application/json", "zip" to "application/zip",
    "mp4" to "video/mp4", "mov" to "video/quicktime", "doc" to "application/msword",
    "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "xls" to "application/vnd.ms-excel",
    "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
)

private fun mimeTypeFor(name: String, imagesOnly: Boolean): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return MIME_BY_EXTENSION[ext] ?: if (imagesOnly) "image/jpeg" else "application/octet-stream"
}

@Composable
actual fun rememberFilePicker(imagesOnly: Boolean, onPicked: (PickedFile?) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val launcher = rememberFilePickerLauncher(
        type = if (imagesOnly) FileKitType.Image else FileKitType.File()
    ) { file: PlatformFile? ->
        if (file == null) {
            onPicked(null)
        } else {
            scope.launch {
                val picked = runCatching {
                    PickedFile(file.name, mimeTypeFor(file.name, imagesOnly), file.readBytes())
                }.getOrNull()
                onPicked(picked)
            }
        }
    }
    return remember(launcher) { { launcher.launch() } }
}

@Composable
actual fun rememberReduceMotion(): Boolean = remember { platform.UIKit.UIAccessibilityIsReduceMotionEnabled() }

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberShareLauncher(): (title: String, url: String) -> Unit = remember {
    { title: String, url: String ->
        val items = mutableListOf<Any>()
        if (title.isNotBlank()) items.add(title)
        items.add(NSURL.URLWithString(url) ?: url)
        val controller = UIActivityViewController(activityItems = items, applicationActivities = null)
        var top: UIViewController? = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (true) {
            val next = top?.presentedViewController ?: break
            top = next
        }
        top?.let { host ->
            // En iPad la hoja es un popover y necesita un punto de anclaje.
            controller.popoverPresentationController?.let { popover ->
                popover.sourceView = host.view
                popover.sourceRect = host.view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
            }
            host.presentViewController(controller, animated = true, completion = null)
        }
    }
}

actual val supportsDeviceNotifications: Boolean = true

@Composable
actual fun rememberNotificationPermissionState(onResult: (Boolean) -> Unit): Pair<Boolean, () -> Unit> {
    var granted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        UNUserNotificationCenter.currentNotificationCenter()
            .getNotificationSettingsWithCompletionHandler { settings ->
                val status = settings?.authorizationStatus
                val isAllowed = status == UNAuthorizationStatusAuthorized ||
                    status == UNAuthorizationStatusProvisional ||
                    status == UNAuthorizationStatusEphemeral
                dispatch_async(dispatch_get_main_queue()) {
                    granted = isAllowed
                    IosNotificationBridge.setAuthorized(isAllowed)
                }
            }
    }

    val request = remember(onResult) {
        {
            val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
            UNUserNotificationCenter.currentNotificationCenter()
                .requestAuthorizationWithOptions(options) { allowed, _ ->
                    dispatch_async(dispatch_get_main_queue()) {
                        granted = allowed
                        IosNotificationBridge.setAuthorized(allowed)
                        onResult(allowed)
                    }
                }
        }
    }
    return granted to request
}
