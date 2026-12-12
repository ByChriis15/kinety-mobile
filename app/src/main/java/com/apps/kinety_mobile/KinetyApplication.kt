package com.apps.kinety_mobile

import android.app.Application
import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.AndroidPlatformServices
import com.apps.kinety_mobile.platform.AppConfig

/**
 * Custom Application class: configura el servidor y crea el contenedor de dependencias compartido.
 */
class KinetyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AppConfig.init(
            apiUrl = BuildConfig.KINETY_API_URL,
            clerkPublishableKey = BuildConfig.CLERK_PUBLISHABLE_KEY
        )
        KinetyGraph.init(AndroidPlatformServices(this))
    }
}
