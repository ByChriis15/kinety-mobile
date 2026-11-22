package com.apps.kinety_mobile

import android.app.Application
import com.apps.kinety_mobile.di.AppContainer
import com.apps.kinety_mobile.di.DefaultAppContainer

/**
 * Custom Application class holding the process-wide [AppContainer] for manual DI.
 */
class KinetyApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
