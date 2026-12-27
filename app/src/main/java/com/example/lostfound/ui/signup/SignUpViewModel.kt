package com.example.lostfound.ui.signup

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
import com.example.lostfound.data.validateConfirmation
import com.example.lostfound.data.validateEmail
import com.example.lostfound.data.validateNewPassword
import com.example.lostfound.ui.auth.AuthStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SignUpUiState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val emailError: CredentialError? = null,
    val passwordError: CredentialError? = null,
    val confirmError: CredentialError? = null,
    val status: AuthStatus = AuthStatus.Idle,
    val offlineMode: Boolean = false,
)

sealed interface SignUpEvent {
    data class EmailChanged(val email: String) : SignUpEvent
    data class PasswordChanged(val password: String) : SignUpEvent
    data class ConfirmPasswordChanged(val password: String) : SignUpEvent
    data object Submit : SignUpEvent
}

/**
 * Sign up with email and password. Submit checks the email, the password length and the confirmation,
 * then asks [auth] to create the account, which also signs the user in. The screen leaves when the state is
 * [AuthStatus.SignedIn]. Passwords are never written to [SavedStateHandle].
 */
class SignUpViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SignUpUiState(email = savedStateHandle.get<String>(EMAIL).orEmpty(), offlineMode = auth.offlineMode),
    )
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

    fun onEvent(event: SignUpEvent) {
        if (_uiState.value.status == AuthStatus.Working || _uiState.value.status == AuthStatus.SignedIn) return
        when (event) {
            is SignUpEvent.EmailChanged -> {
                savedStateHandle[EMAIL] = event.email
                _uiState.update { it.copy(email = event.email, emailError = null, status = AuthStatus.Idle) }
            }
            is SignUpEvent.PasswordChanged ->
                _uiState.update { it.copy(password = event.password, passwordError = null, status = AuthStatus.Idle) }
            is SignUpEvent.ConfirmPasswordChanged ->
                _uiState.update { it.copy(confirmPassword = event.password, confirmError = null, status = AuthStatus.Idle) }
            SignUpEvent.Submit -> submit()
        }
    }

    private fun submit() {
        val state = _uiState.value
        val emailError = validateEmail(state.email)
        val passwordError = validateNewPassword(state.password)
        val confirmError = validateConfirmation(state.password, state.confirmPassword)
        if (emailError != null || passwordError != null || confirmError != null) {
            _uiState.update { it.copy(emailError = emailError, passwordError = passwordError, confirmError = confirmError) }
            return
        }
        _uiState.update { it.copy(status = AuthStatus.Working) }
        viewModelScope.launch {
            val status = when (val result = auth.signUp(state.email.trim(), state.password)) {
                AuthResult.Success -> AuthStatus.SignedIn
                is AuthResult.Failure -> AuthStatus.Failed(result.error)
            }
            _uiState.update { it.copy(status = status) }
        }
    }

    companion object {
        private const val EMAIL = "sign_up_email"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                SignUpViewModel(createSavedStateHandle(), app.container.authRepository)
            }
        }
    }
}
