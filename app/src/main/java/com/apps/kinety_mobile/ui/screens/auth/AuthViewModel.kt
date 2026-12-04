package com.apps.kinety_mobile.ui.screens.auth

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apps.kinety_mobile.OAuthCallbackBus
import com.apps.kinety_mobile.PendingOAuthState
import com.apps.kinety_mobile.data.remote.ClerkAuthOutcome
import com.apps.kinety_mobile.data.repository.KinetyRepository
import com.apps.kinety_mobile.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PasswordRequirement(
    val label: String,
    val isMet: Boolean
)

fun evaluatePasswordRequirements(password: String): List<PasswordRequirement> = listOf(
    PasswordRequirement("Al menos 8 caracteres", password.length >= 8),
    PasswordRequirement("Al menos una letra mayúscula (A-Z)", password.any { it.isUpperCase() }),
    PasswordRequirement("Al menos una letra minúscula (a-z)", password.any { it.isLowerCase() }),
    PasswordRequirement("Al menos un número (0-9)", password.any { it.isDigit() }),
    PasswordRequirement("Al menos un carácter especial (!@#\$...)", password.any { !it.isLetterOrDigit() })
)

data class AuthUiState(
    val currentTheme: AppThemeMode = AppThemeMode.MERLOT_NOIR,
    val isRegisterMode: Boolean = false,
    val fullName: String = "",
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val rememberMe: Boolean = true,
    val pendingVerification: ClerkAuthOutcome.NeedsVerification? = null,
    val otpCode: String = "",
    val errorMessage: String? = null,
    val isLoading: Boolean = false
) {
    val passwordRequirements: List<PasswordRequirement>
        get() = evaluatePasswordRequirements(password)

    val missingPasswordRequirements: List<PasswordRequirement>
        get() = passwordRequirements.filterNot { it.isMet }
}

sealed interface AuthUiEvent {
    data object AuthSuccess : AuthUiEvent
    data class OpenExternalUrl(val url: String) : AuthUiEvent
}

class AuthViewModel(
    private val repository: KinetyRepository
) : ViewModel() {

    private val formState = MutableStateFlow(AuthUiState())

    private val _events = MutableSharedFlow<AuthUiEvent>()
    val events: SharedFlow<AuthUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<AuthUiState> = combine(
        repository.themeModeFlow,
        formState
    ) { theme, form ->
        form.copy(currentTheme = theme)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuthUiState()
    )

    init {
        observeOAuthCallback()
    }

    private fun observeOAuthCallback() {
        viewModelScope.launch {
            OAuthCallbackBus.callbackUri.collect { uri ->
                if (uri != null) {
                    handleOAuthCallback(uri)
                }
            }
        }
    }

    private suspend fun handleOAuthCallback(uri: Uri) {
        val pending = OAuthCallbackBus.pendingOAuth
        OAuthCallbackBus.consume()
        if (pending == null) {
            formState.update {
                it.copy(errorMessage = "No se encontró un intento de inicio de sesión activo. Intenta de nuevo.")
            }
            return
        }
        formState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val nonce = uri.getQueryParameter("rotating_token_nonce")
            val result = repository.completeClerkOAuth(
                signInId = pending.signInId,
                clientToken = pending.clientToken,
                rotatingTokenNonce = nonce,
                rememberMe = formState.value.rememberMe
            )
            OAuthCallbackBus.pendingOAuth = null
            formState.update { it.copy(isLoading = false) }
            result.onSuccess {
                _events.emit(AuthUiEvent.AuthSuccess)
            }.onFailure { err ->
                formState.update {
                    it.copy(errorMessage = err.message ?: "No se pudo completar el inicio de sesión.")
                }
            }
        } catch (e: Exception) {
            OAuthCallbackBus.pendingOAuth = null
            formState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Error al completar el inicio de sesión."
                )
            }
        }
    }

    fun onFullNameChange(value: String) {
        formState.update { it.copy(fullName = value, errorMessage = null) }
    }

    fun onUsernameChange(value: String) {
        formState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onEmailChange(value: String) {
        formState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        formState.update { it.copy(password = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        formState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onRememberMeChange(checked: Boolean) {
        formState.update { it.copy(rememberMe = checked) }
    }

    fun onOtpCodeChange(value: String) {
        formState.update { it.copy(otpCode = value, errorMessage = null) }
    }

    fun toggleAuthMode() {
        formState.update {
            if (it.pendingVerification != null) {
                it.copy(pendingVerification = null, errorMessage = null)
            } else {
                it.copy(isRegisterMode = !it.isRegisterMode, errorMessage = null)
            }
        }
    }

    fun selectTheme(theme: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(theme)
        }
    }

    fun launchOAuth(strategy: String) {
        formState.update { it.copy(errorMessage = null, isLoading = true) }
        viewModelScope.launch {
            val startRes = repository.startClerkOAuth(strategy)
            formState.update { it.copy(isLoading = false) }
            startRes.onSuccess { oauth ->
                OAuthCallbackBus.pendingOAuth = PendingOAuthState(
                    signInId = oauth.signInId,
                    clientToken = oauth.clientToken
                )
                _events.emit(AuthUiEvent.OpenExternalUrl(oauth.externalVerificationUrl))
            }.onFailure { err ->
                formState.update {
                    it.copy(errorMessage = err.message ?: "No se pudo abrir el inicio de sesión.")
                }
            }
        }
    }

    fun submitCredentials() {
        val current = formState.value
        val verification = current.pendingVerification
        if (verification == null && (current.email.isBlank() || current.password.isBlank())) {
            formState.update { it.copy(errorMessage = "Completa correo y contraseña") }
            return
        }
        if (verification == null && current.isRegisterMode && current.username.isBlank()) {
            formState.update { it.copy(errorMessage = "Ingresa un nombre de usuario") }
            return
        }
        if (verification == null && current.isRegisterMode) {
            val missing = current.missingPasswordRequirements
            if (missing.isNotEmpty()) {
                val detail = missing.joinToString("\n") { "• ${it.label}" }
                formState.update {
                    it.copy(errorMessage = "Te falta cumplir estos requisitos de contraseña:\n$detail")
                }
                return
            }
        }

        formState.update { it.copy(errorMessage = null, isLoading = true) }
        viewModelScope.launch {
            if (verification != null) {
                val res = repository.verifyClerkCode(
                    attemptId = verification.attemptId,
                    code = current.otpCode,
                    clientToken = verification.clientToken,
                    isSignUp = verification.isSignUp,
                    rememberMe = current.rememberMe
                )
                formState.update { it.copy(isLoading = false) }
                res.onSuccess {
                    _events.emit(AuthUiEvent.AuthSuccess)
                }.onFailure { err ->
                    formState.update { it.copy(errorMessage = err.message) }
                }
            } else {
                val res = if (current.isRegisterMode) {
                    repository.signUpWithClerk(
                        fullName = current.fullName,
                        username = current.username,
                        email = current.email,
                        password = current.password,
                        rememberMe = current.rememberMe
                    )
                } else {
                    repository.loginWithClerk(current.email, current.password, current.rememberMe)
                }
                formState.update { it.copy(isLoading = false) }
                res.onSuccess { outcome ->
                    when (outcome) {
                        is ClerkAuthOutcome.Complete -> _events.emit(AuthUiEvent.AuthSuccess)
                        is ClerkAuthOutcome.NeedsVerification -> {
                            formState.update {
                                it.copy(pendingVerification = outcome, otpCode = "")
                            }
                        }
                    }
                }.onFailure { err ->
                    formState.update { it.copy(errorMessage = err.message) }
                }
            }
        }
    }
}
