package com.example.lostfound.ui.login

import android.content.res.Configuration
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.theme.LostFoundTheme

/** Stateful entry of Login. Leaves for the list because of the state ([AuthStatus.SignedIn]). */
@Composable
fun LoginRoute(
    viewModel: LoginViewModel,
    onSignedIn: () -> Unit,
    onSignUpClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.status) {
        if (state.status == AuthStatus.SignedIn) onSignedIn()
    }
    LoginScreen(state = state, onEvent = viewModel::onEvent, onSignUpClick = onSignUpClick)
}

/** Login. Stateless: email, password, "Log in" with its progress indicator and error, and the way to Sign up. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    state: LoginUiState,
    onEvent: (LoginEvent) -> Unit,
    onSignUpClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = state.status != AuthStatus.Working && state.status != AuthStatus.SignedIn
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.login_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            )
        },
    ) { padding ->
        AuthLayout(
            heading = stringResource(R.string.login_heading),
            offlineMode = state.offlineMode,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            EmailField(state.email, { onEvent(LoginEvent.EmailChanged(it)) }, state.emailError, enabled)
            PasswordField(
                value = state.password,
                onValueChange = { onEvent(LoginEvent.PasswordChanged(it)) },
                label = stringResource(R.string.field_password),
                testTag = TestTags.FIELD_PASSWORD,
                error = state.passwordError,
                enabled = enabled,
                imeAction = ImeAction.Done,
            )
            SubmitButton(stringResource(R.string.log_in), state.status) { onEvent(LoginEvent.Submit) }
            TextButton(onClick = onSignUpClick, enabled = enabled) {
                Text(stringResource(R.string.go_to_sign_up))
            }
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoginPreview() {
    LostFoundTheme {
        LoginScreen(LoginUiState(email = "test@example.com", offlineMode = true), onEvent = {}, onSignUpClick = {})
    }
}
