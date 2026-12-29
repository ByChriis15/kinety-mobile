package com.apps.kinety_mobile.platform

import com.apps.kinety_mobile.data.model.KinetyNotification

/**
 * Puente multiplataforma para notificaciones nativas del sistema.
 * Android implementa esto con NotificationManager + WorkManager;
 * iOS usa NoOp por ahora hasta conectar UNUserNotificationCenter.
 */
interface PlatformNotificationBridge {
    fun shouldPushAlert(notification: KinetyNotification): Boolean =
        !notification.type.equals("agent", ignoreCase = true)

    fun showNotification(notification: KinetyNotification): Boolean = false
    fun showTestNotification(): Boolean = false
    fun scheduleBackgroundSync() {}
    fun cancelBackgroundSync() {}
}

object NoOpNotificationBridge : PlatformNotificationBridge
