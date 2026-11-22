package com.apps.kinety_mobile.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.data.repository.KinetyRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class SplashDestination {
    LOADING,
    AUTH,
    FEED
}

data class SplashUiState(
    val destination: SplashDestination = SplashDestination.LOADING
)

class SplashViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        resolveSession()
    }

    private fun resolveSession() {
        viewModelScope.launch {
            delay(1_150L)
            val isLoggedIn = repository.isLoggedInFlow.first()
            val rememberMe = repository.rememberMeFlow.first()
            _uiState.value = SplashUiState(
                destination = if (isLoggedIn && rememberMe) {
                    SplashDestination.FEED
                } else {
                    SplashDestination.AUTH
                }
            )
        }
    }
}
