package com.example.lostfound.ui.signup

import android.content.res.Configuration
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lostfound.R
import com.example.lostfound.ui.auth.AuthLayout
import com.example.lostfound.ui.auth.AuthStatus
import com.example.lostfound.ui.auth.EmailField
import com.example.lostfound.ui.auth.PasswordField
import com.example.lostfound.ui.auth.SubmitButton
import com.example.lostfound.ui.common.BackTopAppBar
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.theme.LostFoundTheme

/** Stateful entry of Sign up. Leaves for the list because of the state ([AuthStatus.SignedIn]). */
@Composable
fun SignUpRoute(
    viewModel: SignUpViewModel,
    onSignedUp: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.status) {
        if (state.status == AuthStatus.SignedIn) onSignedUp()
    }
    SignUpScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack)
}

/** Sign up. Stateless: email, password and its confirmation, "Sign up" with its progress indicator and error. */
@Composable
fun SignUpScreen(
    state: SignUpUiState,
    onEvent: (SignUpEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = state.status != AuthStatus.Working && state.status != AuthStatus.SignedIn
    Scaffold(
        modifier = modifier,
        topBar = { BackTopAppBar(title = stringResource(R.string.sign_up_title), onBack = onBack) },
    ) { padding ->
        AuthLayout(
            heading = stringResource(R.string.sign_up_heading),
            offlineMode = state.offlineMode,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            EmailField(state.email, { onEvent(SignUpEvent.EmailChanged(it)) }, state.emailError, enabled)
            PasswordField(
                value = state.password,
                onValueChange = { onEvent(SignUpEvent.PasswordChanged(it)) },
                label = stringResource(R.string.field_new_password),
                testTag = TestTags.FIELD_PASSWORD,
                error = state.passwordError,
                enabled = enabled,
            )
            PasswordField(
                value = state.confirmPassword,
                onValueChange = { onEvent(SignUpEvent.ConfirmPasswordChanged(it)) },
                label = stringResource(R.string.field_confirm_password),
                testTag = TestTags.FIELD_CONFIRM_PASSWORD,
                error = state.confirmError,
                enabled = enabled,
                imeAction = ImeAction.Done,
            )
            SubmitButton(stringResource(R.string.sign_up), state.status) { onEvent(SignUpEvent.Submit) }
            TextButton(onClick = onBack, enabled = enabled) {
                Text(stringResource(R.string.go_to_login))
            }
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SignUpPreview() {
    LostFoundTheme {
        SignUpScreen(SignUpUiState(email = "test@example.com", offlineMode = true), onEvent = {}, onBack = {})
    }
}
