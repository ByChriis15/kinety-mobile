package com.apps.kinety_mobile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingOAuthState(
    val signInId: String,
    val clientToken: String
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleOAuthIntent(intent)
        enableEdgeToEdge()
        setContent {
            KinetyApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "kinety" && data.host == "oauth-callback") {
            OAuthCallbackBus.emit(data)
        }
    }
}
