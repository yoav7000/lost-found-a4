package com.example.lostfound.ui.login

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.AuthError
import com.example.lostfound.data.CredentialError
import com.example.lostfound.data.offline.InMemoryAuthRepository
import com.example.lostfound.ui.MainDispatcherRule
import com.example.lostfound.ui.auth.AuthStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val auth = InMemoryAuthRepository(delayMillis = 0)
    private val handle = SavedStateHandle()

    private suspend fun existingAccount() {
        auth.signUp("test@example.com", "secret123")
        auth.signOut()
    }

    private fun LoginViewModel.type(email: String, password: String) {
        onEvent(LoginEvent.EmailChanged(email))
        onEvent(LoginEvent.PasswordChanged(password))
    }

    @Test
    fun startsEmptyAndSaysWhenItRunsWithoutFirebase() {
        val state = LoginViewModel(handle, auth).uiState.value
        assertEquals(LoginUiState(offlineMode = true), state)
    }

    @Test
    fun submitWithEmptyFieldsShowsRequiredErrors() {
        val viewModel = LoginViewModel(handle, auth)
        viewModel.onEvent(LoginEvent.Submit)
        val state = viewModel.uiState.value
        assertEquals(CredentialError.Required, state.emailError)
        assertEquals(CredentialError.Required, state.passwordError)
        assertEquals(AuthStatus.Idle, state.status)
    }

    @Test
    fun aMalformedEmailIsRejectedBeforeAskingFirebase() {
        val viewModel = LoginViewModel(handle, auth)
        viewModel.type("test.example.com", "secret123")
        viewModel.onEvent(LoginEvent.Submit)
        assertEquals(CredentialError.InvalidEmail, viewModel.uiState.value.emailError)
        assertEquals(AuthStatus.Idle, viewModel.uiState.value.status)
    }

    @Test
    fun aWrongPasswordFailsAndTypingAgainClearsTheMessage() = runTest {
        existingAccount()
        val viewModel = LoginViewModel(handle, auth)
        viewModel.type("test@example.com", "wrong-password")
        viewModel.onEvent(LoginEvent.Submit)

        assertEquals(AuthStatus.Failed(AuthError.WrongCredentials), viewModel.uiState.value.status)
        assertNull(auth.currentUser.value)

        viewModel.onEvent(LoginEvent.PasswordChanged("secret123"))
        assertEquals(AuthStatus.Idle, viewModel.uiState.value.status)
    }

    @Test
    fun theRightPasswordSignsInAndTheStateSaysSoSoTheScreenLeaves() = runTest {
        existingAccount()
        val viewModel = LoginViewModel(handle, auth)
        viewModel.type(" test@example.com ", "secret123")
        viewModel.onEvent(LoginEvent.Submit)

        assertEquals(AuthStatus.SignedIn, viewModel.uiState.value.status)
        assertEquals("test@example.com", auth.currentUser.value?.email)
    }

    @Test
    fun theStateIsWorkingWhileTheRequestRunsAndIgnoresInput() = runTest {
        val slowAuth = InMemoryAuthRepository(delayMillis = 1_000)
        slowAuth.signUp("test@example.com", "secret123")
        slowAuth.signOut()
        val viewModel = LoginViewModel(handle, slowAuth)
        viewModel.type("test@example.com", "secret123")

        viewModel.onEvent(LoginEvent.Submit)
        assertEquals(AuthStatus.Working, viewModel.uiState.value.status)
        viewModel.onEvent(LoginEvent.EmailChanged("someone-else@example.com"))
        assertEquals("test@example.com", viewModel.uiState.value.email)

        advanceUntilIdle()
        assertEquals(AuthStatus.SignedIn, viewModel.uiState.value.status)
    }

    @Test
    fun theEmailSurvivesProcessDeathButThePasswordIsNeverSaved() {
        val viewModel = LoginViewModel(handle, auth)
        viewModel.type("test@example.com", "secret123")
        assertTrue(handle.keys().none { handle.get<Any>(it) == "secret123" })

        val restored = LoginViewModel(handle, auth)
        assertEquals("test@example.com", restored.uiState.value.email)
        assertEquals("", restored.uiState.value.password)
    }
}
