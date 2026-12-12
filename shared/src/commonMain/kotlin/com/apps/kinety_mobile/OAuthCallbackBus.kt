package com.apps.kinety_mobile

import io.ktor.http.Url
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PendingOAuthState(
    val signInId: String,
    val clientToken: String
)

/**
 * Process-scoped holder so OAuth state & callback URI are never lost while the browser is in foreground.
 * Android lo alimenta desde MainActivity (intent `kinety://oauth-callback`) e iOS desde `onOpenURL`
 * o la sesión de autenticación web.
 */
object OAuthCallbackBus {
    const val CALLBACK_SCHEME = "kinety"
    const val CALLBACK_HOST = "oauth-callback"

    var pendingOAuth: PendingOAuthState? = null

    private val _callbackUri = MutableStateFlow<String?>(null)
    val callbackUri: StateFlow<String?> = _callbackUri.asStateFlow()

    /** Acepta solo `kinety://oauth-callback...`; devuelve si la URL era para Kinety. */
    fun emit(uri: String): Boolean {
        val isCallback = uri.startsWith("$CALLBACK_SCHEME://$CALLBACK_HOST")
        if (isCallback) _callbackUri.value = uri
        return isCallback
    }

    fun consume() {
        _callbackUri.value = null
    }

    fun queryParameter(uri: String, name: String): String? =
        runCatching { Url(uri).parameters[name] }.getOrNull()
}
