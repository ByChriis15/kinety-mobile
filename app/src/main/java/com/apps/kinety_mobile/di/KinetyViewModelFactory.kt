package com.apps.kinety_mobile.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.apps.kinety_mobile.KinetyApplication
import com.apps.kinety_mobile.ui.MainViewModel
import com.apps.kinety_mobile.ui.screens.auth.AuthViewModel
import com.apps.kinety_mobile.ui.screens.feed.FeedViewModel
import com.apps.kinety_mobile.ui.screens.inbox.InboxViewModel
import com.apps.kinety_mobile.ui.screens.issues.IssueDetailViewModel
import com.apps.kinety_mobile.ui.screens.issues.UpsertIssueViewModel
import com.apps.kinety_mobile.ui.screens.projects.ProjectDetailViewModel
import com.apps.kinety_mobile.ui.screens.projects.ProjectsViewModel
import com.apps.kinety_mobile.ui.screens.review.LiveReviewSessionViewModel
import com.apps.kinety_mobile.ui.screens.review.ReviewHubViewModel
import com.apps.kinety_mobile.ui.screens.settings.SettingsViewModel
import com.apps.kinety_mobile.ui.screens.splash.SplashViewModel

/**
 * Centralized [ViewModelProvider.Factory] that injects the [com.apps.kinety_mobile.data.repository.KinetyRepository]
 * abstraction from [KinetyApplication.container] into every ViewModel.
 */
object KinetyViewModelFactory {

    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            MainViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            SplashViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            AuthViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            FeedViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            InboxViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            ProjectsViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            ProjectDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = kinetyApplication().container.kinetyRepository
            )
        }
        initializer {
            IssueDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = kinetyApplication().container.kinetyRepository
            )
        }
        initializer {
            UpsertIssueViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = kinetyApplication().container.kinetyRepository
            )
        }
        initializer {
            SettingsViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            ReviewHubViewModel(repository = kinetyApplication().container.kinetyRepository)
        }
        initializer {
            val container = kinetyApplication().container
            LiveReviewSessionViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = container.kinetyRepository,
                rtcClientFactory = container::createRemoteReviewRtcClient
            )
        }
    }
}

private fun CreationExtras.kinetyApplication(): KinetyApplication =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as KinetyApplication
