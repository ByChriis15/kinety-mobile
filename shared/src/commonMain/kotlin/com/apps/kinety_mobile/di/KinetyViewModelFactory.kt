package com.apps.kinety_mobile.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.apps.kinety_mobile.ui.MainViewModel
import com.apps.kinety_mobile.ui.screens.auth.AuthViewModel
import com.apps.kinety_mobile.ui.screens.feed.FeedViewModel
import com.apps.kinety_mobile.ui.screens.inbox.InboxViewModel
import com.apps.kinety_mobile.ui.screens.issues.IssueDetailViewModel
import com.apps.kinety_mobile.ui.screens.issues.UpsertIssueViewModel
import com.apps.kinety_mobile.ui.screens.projects.ProjectDetailViewModel
import com.apps.kinety_mobile.ui.screens.projects.ProjectsViewModel
import com.apps.kinety_mobile.ui.screens.review.ReviewHubViewModel
import com.apps.kinety_mobile.ui.screens.settings.SettingsViewModel
import com.apps.kinety_mobile.ui.screens.splash.SplashViewModel
import com.apps.kinety_mobile.ui.screens.tickets.TicketDetailViewModel
import com.apps.kinety_mobile.ui.screens.tickets.TicketsViewModel

/**
 * Centralized [ViewModelProvider.Factory] that injects the [com.apps.kinety_mobile.data.repository.KinetyRepository]
 * abstraction from [KinetyGraph.container] into every ViewModel.
 */
object KinetyViewModelFactory {

    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            MainViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            SplashViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            AuthViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            FeedViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            InboxViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            ProjectsViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            ProjectDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = KinetyGraph.container.kinetyRepository
            )
        }
        initializer {
            IssueDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = KinetyGraph.container.kinetyRepository
            )
        }
        initializer {
            UpsertIssueViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = KinetyGraph.container.kinetyRepository
            )
        }
        initializer {
            SettingsViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            ReviewHubViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            TicketsViewModel(repository = KinetyGraph.container.kinetyRepository)
        }
        initializer {
            TicketDetailViewModel(
                savedStateHandle = createSavedStateHandle(),
                repository = KinetyGraph.container.kinetyRepository
            )
        }
    }
}
