package com.apps.kinety_mobile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.apps.kinety_mobile.notifications.KinetyNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingOAuthState(
    val signInId: String,
    val clientToken: String
)

data class PendingDeepLink(
    val issueId: String? = null,
    val openInbox: Boolean = false,
    val notificationId: String? = null
)

/**
 * Process-scoped holder so OAuth state & callback URI are never lost while Chrome is in foreground.
 */
object OAuthCallbackBus {
    var pendingOAuth: PendingOAuthState? = null

    private val _callbackUri = MutableStateFlow<Uri?>(null)
    val callbackUri: StateFlow<Uri?> = _callbackUri.asStateFlow()

    fun emit(uri: Uri) {
        _callbackUri.value = uri
    }

    fun consume() {
        _callbackUri.value = null
    }
}

/**
 * Process-scoped holder for notification taps and kinety:// deep links.
 */
object DeepLinkBus {
    private val _pending = MutableStateFlow<PendingDeepLink?>(null)
    val pending: StateFlow<PendingDeepLink?> = _pending.asStateFlow()

    fun emit(link: PendingDeepLink) {
        _pending.value = link
    }

    fun consume() {
        _pending.value = null
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            KinetyApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data != null && data.scheme == "kinety") {
            when (data.host) {
                "oauth-callback" -> {
                    OAuthCallbackBus.emit(data)
                    return
                }
                "issue" -> {
                    val issueId = data.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
                    val notifId = intent.getStringExtra(KinetyNotificationHelper.EXTRA_NOTIFICATION_ID)
                    if (issueId != null) {
                        DeepLinkBus.emit(PendingDeepLink(issueId = issueId, notificationId = notifId))
                        return
                    }
                }
                "inbox" -> {
                    val notifId = intent.getStringExtra(KinetyNotificationHelper.EXTRA_NOTIFICATION_ID)
                    DeepLinkBus.emit(PendingDeepLink(openInbox = true, notificationId = notifId))
                    return
                }
            }
        }

        val extraIssueId = intent.getStringExtra(KinetyNotificationHelper.EXTRA_ISSUE_ID)
        val extraOpenInbox = intent.getBooleanExtra(KinetyNotificationHelper.EXTRA_OPEN_INBOX, false)
        val notifId = intent.getStringExtra(KinetyNotificationHelper.EXTRA_NOTIFICATION_ID)
        if (!extraIssueId.isNullOrBlank()) {
            DeepLinkBus.emit(PendingDeepLink(issueId = extraIssueId, notificationId = notifId))
        } else if (extraOpenInbox) {
            DeepLinkBus.emit(PendingDeepLink(openInbox = true, notificationId = notifId))
        }
    }
}
