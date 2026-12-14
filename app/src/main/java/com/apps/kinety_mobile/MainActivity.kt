package com.apps.kinety_mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleOAuthIntent(intent)
        // Al recrear la actividad (rotación, tema) el intent original sigue ahí: no se vuelve a abrir el enlace.
        if (savedInstanceState == null) handleDeepLinkIntent(intent)
        enableEdgeToEdge()
        setContent {
            KinetyApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == OAuthCallbackBus.CALLBACK_SCHEME && data.host == OAuthCallbackBus.CALLBACK_HOST) {
            OAuthCallbackBus.emit(data.toString())
        }
    }

    /** Atajos del ícono, enlaces `kinety://app/...` y enlaces web de kinety.app. */
    private fun handleDeepLinkIntent(intent: Intent?) {
        val data = intent?.data ?: return
        DeepLinkBus.emit(data.toString())
    }
}
