package com.apps.kinety_mobile.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.apps.kinety_mobile.data.local.UserSessionManager
import com.apps.kinety_mobile.data.model.AuthMode
import com.apps.kinety_mobile.data.remote.ClerkAuthClient
import com.apps.kinety_mobile.data.remote.KinetyApiClient
import kotlinx.coroutines.flow.first

/**
 * Periodic background worker that checks for new unread Kinety notifications
 * while the app is closed or backgrounded and dispatches native Android alerts.
 */
class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val session = UserSessionManager(applicationContext)
        val isLoggedIn = session.isLoggedInFlow.first()
        val enabled = session.notificationsEnabledFlow.first()
        val authMode = session.authModeFlow.first()

        if (!isLoggedIn || !enabled || authMode == AuthMode.LOCAL || !session.isServerConfigured) {
            return Result.success()
        }
        if (!KinetyNotificationHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val token = resolveToken(session, authMode) ?: return Result.success()
        val res = KinetyApiClient.listNotifications(session.backendUrl, token)
        val list = res.getOrNull() ?: return Result.retry()

        val seeded = session.notifiedIdsSeededFlow.first()
        val alreadyNotified = session.notifiedIdsFlow.first()
        val unread = list.filter { !it.read && !it.archived }

        if (!seeded) {
            session.markNotifiedIds(unread.map { it.id }, markSeeded = true)
            return Result.success()
        }

        val fresh = unread.filter { it.id !in alreadyNotified }
        if (fresh.isNotEmpty()) {
            fresh.filter { KinetyNotificationHelper.shouldPushAlert(it) }
                .take(5)
                .forEach { notif ->
                    KinetyNotificationHelper.showNotification(applicationContext, notif)
                }
            session.markNotifiedIds(fresh.map { it.id }, markSeeded = true)
        }

        return Result.success()
    }

    private suspend fun resolveToken(session: UserSessionManager, authMode: AuthMode): String? {
        val pat = session.apiTokenFlow.first()
        if (pat.isNotBlank()) return pat
        if (authMode == AuthMode.CLERK && session.isClerkConfigured) {
            val sessionId = session.clerkSessionIdFlow.first()
            val clientToken = session.clerkClientTokenFlow.first()
            if (sessionId.isNotBlank() && clientToken.isNotBlank()) {
                val refreshed = ClerkAuthClient.refreshSessionJwt(
                    session.clerkPublishableKey,
                    sessionId,
                    clientToken
                ).getOrNull()
                if (refreshed != null) {
                    if (refreshed.clientToken.isNotBlank() && refreshed.clientToken != clientToken) {
                        session.saveClerkSession(refreshed.sessionId, refreshed.clientToken)
                    }
                    return refreshed.jwt
                }
            }
        }
        return null
    }
}
