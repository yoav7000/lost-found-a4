package com.example.lostfound.ui.login

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.lostfound.LostFoundApplication
import com.example.lostfound.data.AuthRepository
import com.example.lostfound.data.AuthResult
import com.example.lostfound.data.CredentialError
import com.example.lostfound.data.validateEmail
import com.example.lostfound.data.validateLoginPassword
import com.example.lostfound.ui.auth.AuthStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: CredentialError? = null,
    val passwordError: CredentialError? = null,
    val status: AuthStatus = AuthStatus.Idle,
    val offlineMode: Boolean = false,
)

sealed interface LoginEvent {
    data class EmailChanged(val email: String) : LoginEvent
    data class PasswordChanged(val password: String) : LoginEvent
    data object Submit : LoginEvent
}

/**
 * Login with email and password. Submit checks the fields, then asks [auth] (asynchronously; the state is
 * Working meanwhile). The screen leaves when the state is [AuthStatus.SignedIn]. The email is kept in
 * [SavedStateHandle]; the password never is.
 */
class LoginViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(email = savedStateHandle.get<String>(EMAIL).orEmpty(), offlineMode = auth.offlineMode),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEvent(event: LoginEvent) {
        if (_uiState.value.status == AuthStatus.Working || _uiState.value.status == AuthStatus.SignedIn) return
        when (event) {
            is LoginEvent.EmailChanged -> {
                savedStateHandle[EMAIL] = event.email
                _uiState.update { it.copy(email = event.email, emailError = null, status = AuthStatus.Idle) }
            }
            is LoginEvent.PasswordChanged ->
                _uiState.update { it.copy(password = event.password, passwordError = null, status = AuthStatus.Idle) }
            LoginEvent.Submit -> submit()
        }
    }

    private fun submit() {
        val state = _uiState.value
        val emailError = validateEmail(state.email)
        val passwordError = validateLoginPassword(state.password)
        if (emailError != null || passwordError != null) {
            _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _uiState.update { it.copy(status = AuthStatus.Working) }
        viewModelScope.launch {
            val status = when (val result = auth.signIn(state.email.trim(), state.password)) {
                AuthResult.Success -> AuthStatus.SignedIn
                is AuthResult.Failure -> AuthStatus.Failed(result.error)
            }
            _uiState.update { it.copy(status = status) }
        }
    }

    companion object {
        private const val EMAIL = "login_email"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                LoginViewModel(createSavedStateHandle(), app.container.authRepository)
            }
        }
    }
}
