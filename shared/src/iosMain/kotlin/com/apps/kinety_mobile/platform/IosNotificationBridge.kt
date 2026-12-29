package com.apps.kinety_mobile.platform

import com.apps.kinety_mobile.DeepLinkBus
import com.apps.kinety_mobile.data.model.KinetyNotification
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSCharacterSet
import platform.Foundation.NSString
import platform.Foundation.URLPathAllowedCharacterSet
import platform.Foundation.URLQueryAllowedCharacterSet
import platform.Foundation.stringByAddingPercentEncodingWithAllowedCharacters
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

private const val USER_INFO_DEEP_LINK = "kinety_deep_link"

/**
 * Delegado de UNUserNotificationCenter: permite mostrar alertas en primer plano
 * y redirigir el toque del usuario al DeepLinkBus compartido.
 */
@OptIn(ExperimentalForeignApi::class)
class IosNotificationCenterDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit
    ) {
        withCompletionHandler(
            UNNotificationPresentationOptionBanner or
                UNNotificationPresentationOptionList or
                UNNotificationPresentationOptionSound
        )
    }

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit
    ) {
        val url = didReceiveNotificationResponse.notification.request.content.userInfo[USER_INFO_DEEP_LINK] as? String
        if (!url.isNullOrBlank()) {
            DeepLinkBus.emit(url)
        }
        withCompletionHandler()
    }
}

/**
 * Implementación de notificaciones locales nativas de iOS usando UNUserNotificationCenter.
 */
@OptIn(ExperimentalForeignApi::class)
class IosNotificationBridge : PlatformNotificationBridge {

    init {
        refreshAuthorizationStatus()
    }

    fun refreshAuthorizationStatus(onResolved: ((Boolean) -> Unit)? = null) {
        UNUserNotificationCenter.currentNotificationCenter()
            .getNotificationSettingsWithCompletionHandler { settings ->
                val status = settings?.authorizationStatus
                val authorized = status == UNAuthorizationStatusAuthorized ||
                    status == UNAuthorizationStatusProvisional ||
                    status == UNAuthorizationStatusEphemeral
                authorizedFlag.set(authorized)
                onResolved?.invoke(authorized)
            }
    }

    override fun shouldPushAlert(notification: KinetyNotification): Boolean {
        if (notification.type.equals("agent", ignoreCase = true)) return false
        return true
    }

    override fun showNotification(notification: KinetyNotification): Boolean {
        if (!shouldPushAlert(notification)) return false
        val (title, detail) = if (notification.type.equals("ticket", ignoreCase = true)) {
            val eventTitle = buildString {
                append(notification.detail.ifBlank { "Actualización de ticket" })
                if (!notification.appName.isNullOrBlank()) {
                    append(" · ")
                    append(notification.appName)
                }
            }
            val ticketBody = buildString {
                if (notification.occurrences > 1) {
                    append("(${notification.occurrences}×) ")
                }
                append(notification.title.ifBlank { "Toca para ver los detalles en Kinety." })
            }
            eventTitle to ticketBody
        } else {
            val t = notification.title.ifBlank { "Nueva actividad en Kinety" }
            val d = notification.detail.ifBlank { "Toca para ver los detalles en Kinety." }
            t to d
        }

        val deepLink = buildDeepLinkUrl(
            issueId = notification.issueId,
            ticketId = notification.ticketId,
            notificationId = notification.id
        )

        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(detail)
            setSound(UNNotificationSound.defaultSound())
            setUserInfo(mapOf<Any?, Any?>(USER_INFO_DEEP_LINK to deepLink))
        }

        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(0.2, repeats = false)
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = notification.id.ifBlank { "kinety-${nowMillis()}" },
            content = content,
            trigger = trigger
        )
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { err ->
            if (err != null) {
                logWarn("IosNotifications", "No se pudo programar notificación: ${err.localizedDescription}")
            }
        }
        return authorizedFlag.get()
    }

    override fun showTestNotification(): Boolean {
        val sample = KinetyNotification(
            id = "kinety-test-${nowMillis()}",
            type = "issue_assigned",
            title = "Notificaciones de Kinety activas",
            detail = "Recibirás alertas en tiempo real de tus issues, menciones e invitaciones de workspace."
        )
        showNotification(sample)
        return authorizedFlag.get()
    }

    override fun scheduleBackgroundSync() {
        onScheduleBackgroundSync?.invoke()
    }

    override fun cancelBackgroundSync() {
        onCancelBackgroundSync?.invoke()
    }

    private fun buildDeepLinkUrl(
        issueId: String?,
        ticketId: String?,
        notificationId: String?
    ): String {
        val query = if (!notificationId.isNullOrBlank()) {
            "?notificationId=${encodeQuery(notificationId)}"
        } else {
            ""
        }
        return when {
            !issueId.isNullOrBlank() -> "kinety://app/issue/${encodePath(issueId)}$query"
            !ticketId.isNullOrBlank() -> "kinety://app/ticket/${encodePath(ticketId)}$query"
            else -> "kinety://app/inbox$query"
        }
    }

    @Suppress("CAST_NEVER_SUCCEEDS")
    private fun encodePath(value: String): String =
        (value as NSString).stringByAddingPercentEncodingWithAllowedCharacters(
            NSCharacterSet.URLPathAllowedCharacterSet
        ) ?: value

    @Suppress("CAST_NEVER_SUCCEEDS")
    private fun encodeQuery(value: String): String =
        (value as NSString).stringByAddingPercentEncodingWithAllowedCharacters(
            NSCharacterSet.URLQueryAllowedCharacterSet
        ) ?: value

    companion object {
        private val authorizedFlag = AtomicBoolean(false)
        private var delegate: IosNotificationCenterDelegate? = null
        var onScheduleBackgroundSync: (() -> Unit)? = null
        var onCancelBackgroundSync: (() -> Unit)? = null

        fun setAuthorized(authorized: Boolean) {
            authorizedFlag.set(authorized)
        }

        fun installDelegate() {
            if (delegate == null) {
                val created = IosNotificationCenterDelegate()
                delegate = created
                UNUserNotificationCenter.currentNotificationCenter().delegate = created
            }
        }
    }
}
