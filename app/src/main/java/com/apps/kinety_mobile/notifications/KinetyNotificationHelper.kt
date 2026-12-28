package com.apps.kinety_mobile.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.apps.kinety_mobile.MainActivity
import com.apps.kinety_mobile.R
import com.apps.kinety_mobile.data.model.KinetyNotification
import com.apps.kinety_mobile.platform.PlatformNotificationBridge
import java.util.concurrent.TimeUnit

class AndroidNotificationBridge(context: Context) : PlatformNotificationBridge {
    private val appContext = context.applicationContext

    override fun shouldPushAlert(notification: KinetyNotification): Boolean =
        KinetyNotificationHelper.shouldPushAlert(notification)

    override fun showNotification(notification: KinetyNotification): Boolean =
        KinetyNotificationHelper.showNotification(appContext, notification)

    override fun showTestNotification(): Boolean =
        KinetyNotificationHelper.showTestNotification(appContext)

    override fun scheduleBackgroundSync() =
        KinetyNotificationHelper.scheduleBackgroundSync(appContext)

    override fun cancelBackgroundSync() =
        KinetyNotificationHelper.cancelBackgroundSync(appContext)
}

object KinetyNotificationHelper {

    const val CHANNEL_ISSUES = "kinety_issues"
    const val CHANNEL_INVITATIONS = "kinety_invitations"
    const val CHANNEL_GENERAL = "kinety_general"

    const val EXTRA_ISSUE_ID = "kinety_extra_issue_id"
    const val EXTRA_TICKET_ID = "kinety_extra_ticket_id"
    const val EXTRA_OPEN_INBOX = "kinety_extra_open_inbox"
    const val EXTRA_NOTIFICATION_ID = "kinety_extra_notification_id"

    private const val WORK_NAME = "kinety_notification_background_sync"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val issuesChannel = NotificationChannel(
            CHANNEL_ISSUES,
            "Issues y menciones",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Asignaciones, menciones, comentarios y cambios en tus issues."
            enableVibration(true)
        }

        val invitationsChannel = NotificationChannel(
            CHANNEL_INVITATIONS,
            "Invitaciones de workspace",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Invitaciones para unirte a workspaces de tu equipo."
            enableVibration(true)
        }

        val generalChannel = NotificationChannel(
            CHANNEL_GENERAL,
            "Actividad general",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Novedades y actividad general de Kinety."
        }

        manager.createNotificationChannel(issuesChannel)
        manager.createNotificationChannel(invitationsChannel)
        manager.createNotificationChannel(generalChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!systemEnabled) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    /**
     * Returns true when a notification should trigger a native Android push alert.
     * Self-initiated Carion agent action logs ('agent') stay silent in the inbox.
     */
    fun shouldPushAlert(notification: KinetyNotification): Boolean {
        if (notification.type.equals("agent", ignoreCase = true)) return false
        return true
    }

    fun showNotification(context: Context, notification: KinetyNotification): Boolean {
        if (!hasNotificationPermission(context)) return false
        if (!shouldPushAlert(notification)) return false
        ensureChannels(context)

        val channelId = when {
            notification.type.contains("invitation", ignoreCase = true) -> CHANNEL_INVITATIONS
            !notification.issueId.isNullOrBlank() ||
                notification.type.contains("issue", ignoreCase = true) ||
                notification.type.contains("assignment", ignoreCase = true) ||
                notification.type.contains("mention", ignoreCase = true) ||
                notification.type.contains("comment", ignoreCase = true) -> CHANNEL_ISSUES
            else -> CHANNEL_GENERAL
        }

        val intent = buildDeepLinkIntent(
            context = context,
            issueId = notification.issueId,
            ticketId = notification.ticketId,
            notificationId = notification.id
        )

        val requestCode = notification.id.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(
                if (channelId == CHANNEL_GENERAL) NotificationCompat.PRIORITY_DEFAULT
                else NotificationCompat.PRIORITY_HIGH
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showTestNotification(context: Context): Boolean {
        val sample = KinetyNotification(
            id = "kinety-test-${System.currentTimeMillis()}",
            type = "issue_assigned",
            title = "Notificaciones de Kinety activas",
            detail = "Recibirás alertas en tiempo real de tus issues, menciones e invitaciones de workspace."
        )
        return showNotification(context, sample)
    }

    fun scheduleBackgroundSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<NotificationSyncWorker>(
            15,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelBackgroundSync(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    private fun buildDeepLinkIntent(
        context: Context,
        issueId: String?,
        ticketId: String?,
        notificationId: String?
    ): Intent {
        val query = if (!notificationId.isNullOrBlank()) "?notificationId=${Uri.encode(notificationId)}" else ""
        val uri = when {
            !issueId.isNullOrBlank() -> Uri.parse("kinety://app/issue/${Uri.encode(issueId)}$query")
            !ticketId.isNullOrBlank() -> Uri.parse("kinety://app/ticket/${Uri.encode(ticketId)}$query")
            else -> Uri.parse("kinety://app/inbox$query")
        }
        return Intent(Intent.ACTION_VIEW, uri, context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!issueId.isNullOrBlank()) {
                putExtra(EXTRA_ISSUE_ID, issueId)
            } else if (!ticketId.isNullOrBlank()) {
                putExtra(EXTRA_TICKET_ID, ticketId)
            } else {
                putExtra(EXTRA_OPEN_INBOX, true)
            }
            if (!notificationId.isNullOrBlank()) {
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
        }
    }
}
