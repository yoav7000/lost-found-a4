package com.example.lostfound.ui.signup

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.AuthError
import com.example.lostfound.data.CredentialError
import com.example.lostfound.data.offline.InMemoryAuthRepository
import com.example.lostfound.ui.MainDispatcherRule
import com.example.lostfound.ui.auth.AuthStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SignUpViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val auth = InMemoryAuthRepository(delayMillis = 0)
    private val viewModel = SignUpViewModel(SavedStateHandle(), auth)

    private fun type(email: String, password: String, confirm: String) {
        viewModel.onEvent(SignUpEvent.EmailChanged(email))
        viewModel.onEvent(SignUpEvent.PasswordChanged(password))
        viewModel.onEvent(SignUpEvent.ConfirmPasswordChanged(confirm))
    }

    @Test
    fun emptyFieldsShowRequiredErrors() {
        viewModel.onEvent(SignUpEvent.Submit)
        val state = viewModel.uiState.value
        assertEquals(CredentialError.Required, state.emailError)
        assertEquals(CredentialError.Required, state.passwordError)
        assertEquals(CredentialError.Required, state.confirmError)
        assertNull(auth.currentUser.value)
    }

    @Test
    fun aShortPasswordAndAWrongConfirmationAreRejected() {
        type("test@example.com", "12345", "12346")
        viewModel.onEvent(SignUpEvent.Submit)
        val state = viewModel.uiState.value
        assertNull(state.emailError)
        assertEquals(CredentialError.TooShort, state.passwordError)
        assertEquals(CredentialError.Mismatch, state.confirmError)
        assertEquals(AuthStatus.Idle, state.status)
    }

    @Test
    fun changingAFieldClearsItsError() {
        viewModel.onEvent(SignUpEvent.Submit)
        viewModel.onEvent(SignUpEvent.EmailChanged("test@example.com"))
        assertNull(viewModel.uiState.value.emailError)
        assertEquals(CredentialError.Required, viewModel.uiState.value.passwordError)
    }

    @Test
    fun aValidFormCreatesTheAccountAndSignsIn() = runTest {
        type("test@example.com", "secret123", "secret123")
        viewModel.onEvent(SignUpEvent.Submit)
        assertEquals(AuthStatus.SignedIn, viewModel.uiState.value.status)
        assertEquals("test@example.com", auth.currentUser.value?.email)
    }

    @Test
    fun anEmailThatAlreadyHasAnAccountFails() = runTest {
        auth.signUp("test@example.com", "secret123")
        auth.signOut()
        type("test@example.com", "another123", "another123")
        viewModel.onEvent(SignUpEvent.Submit)
        assertEquals(AuthStatus.Failed(AuthError.EmailInUse), viewModel.uiState.value.status)
        assertNull(auth.currentUser.value)
    }
}
