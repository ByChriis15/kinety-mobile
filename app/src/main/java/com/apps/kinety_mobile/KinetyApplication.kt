package com.apps.kinety_mobile

import android.app.Application
import com.apps.kinety_mobile.di.AppContainer
import com.apps.kinety_mobile.di.DefaultAppContainer
import com.apps.kinety_mobile.notifications.KinetyNotificationHelper

/**
 * Custom Application class holding the process-wide [AppContainer] for manual DI.
 */
class KinetyApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        KinetyNotificationHelper.ensureChannels(this)
        container = DefaultAppContainer(this)
    }
}
