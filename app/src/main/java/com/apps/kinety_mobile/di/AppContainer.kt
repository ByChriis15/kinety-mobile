package com.apps.kinety_mobile.di

import android.content.Context
import com.apps.kinety_mobile.data.local.KinetyDatabaseHelper
import com.apps.kinety_mobile.data.local.UserSessionManager
import com.apps.kinety_mobile.data.remote.NetworkConnectivityMonitor
import com.apps.kinety_mobile.data.remote.RemoteReviewRtcClient
import com.apps.kinety_mobile.data.repository.DefaultKinetyRepository
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.Dispatchers

/**
 * Manual Dependency Injection container for Kinety Mobile.
 * Centralizes dependency creation so ViewModels never instantiate repositories directly.
 */
interface AppContainer {
    val kinetyRepository: KinetyRepository
    fun createRemoteReviewRtcClient(
        onLocalAnswer: (sdp: String, hostPeerId: String) -> Unit,
        onLocalIceCandidate: (candidate: String, sdpMid: String?, sdpMLineIndex: Int, hostPeerId: String) -> Unit
    ): RemoteReviewRtcClient
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    private val databaseHelper: KinetyDatabaseHelper by lazy {
        KinetyDatabaseHelper(appContext)
    }

    private val sessionManager: UserSessionManager by lazy {
        UserSessionManager(appContext)
    }

    private val connectivityMonitor: NetworkConnectivityMonitor by lazy {
        NetworkConnectivityMonitor(appContext)
    }

    override val kinetyRepository: KinetyRepository by lazy {
        DefaultKinetyRepository(
            appContext = appContext,
            dbHelper = databaseHelper,
            sessionManager = sessionManager,
            connectivityMonitor = connectivityMonitor,
            ioDispatcher = Dispatchers.IO
        )
    }

    override fun createRemoteReviewRtcClient(
        onLocalAnswer: (sdp: String, hostPeerId: String) -> Unit,
        onLocalIceCandidate: (candidate: String, sdpMid: String?, sdpMLineIndex: Int, hostPeerId: String) -> Unit
    ): RemoteReviewRtcClient = RemoteReviewRtcClient(
        context = appContext,
        onLocalAnswer = onLocalAnswer,
        onLocalIceCandidate = onLocalIceCandidate
    )
}
