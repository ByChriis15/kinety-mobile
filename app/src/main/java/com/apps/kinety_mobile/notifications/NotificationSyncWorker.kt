package com.apps.kinety_mobile.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.apps.kinety_mobile.di.KinetyGraph
import kotlinx.coroutines.flow.first

/**
 * Periodic background worker that checks for new unread Kinety notifications
 * while the app is closed or backgrounded and dispatches native Android alerts
 * through the shared repository (reusing the single DataStore instance).
 */
class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!KinetyNotificationHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        val repo = runCatching { KinetyGraph.container.kinetyRepository }.getOrNull()
            ?: return Result.success()

        val isLoggedIn = repo.isLoggedInFlow.first()
        val enabled = repo.notificationsEnabledFlow.first()
        if (!isLoggedIn || !enabled) {
            return Result.success()
        }

        return runCatching {
            repo.refreshNotifications()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
