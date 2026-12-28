package com.example.lostfound.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.lostfound.R
import com.example.lostfound.data.CredentialError
import com.example.lostfound.ui.common.LabeledField
import com.example.lostfound.ui.common.OfflineNotice
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.common.message

/**
 * The layout shared by Login and Sign up: the app's picture, a heading, the offline notice, then [content].
 * [modifier] holds the Scaffold's padding and must also consume it (consumeWindowInsets), or the
 * navigation bar's height is added twice while the keyboard is open.
 */
@Composable
fun AuthLayout(
    heading: String,
    offlineMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.item_picture),
            contentDescription = null,
            modifier = Modifier
                .size(88.dp)
                .clip(MaterialTheme.shapes.large),
        )
        Text(heading, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (offlineMode) OfflineNotice()
        content()
    }
}

@Composable
fun EmailField(value: String, onValueChange: (String) -> Unit, error: CredentialError?, enabled: Boolean) {
    LabeledField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.field_email),
        icon = rememberVectorPainter(Icons.Filled.Email),
        testTag = TestTags.FIELD_EMAIL,
        errorMessage = error?.message(),
        enabled = enabled,
        keyboardType = KeyboardType.Email,
    )
}

/** A password field: the same field design, with the text hidden. */
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    testTag: String,
    error: CredentialError?,
    enabled: Boolean,
    imeAction: ImeAction = ImeAction.Next,
) {
    LabeledField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        icon = rememberVectorPainter(Icons.Filled.Lock),
        testTag = testTag,
        errorMessage = error?.message(),
        enabled = enabled,
        keyboardType = KeyboardType.Password,
        imeAction = imeAction,
        visualTransformation = PasswordVisualTransformation(),
    )
}

/** The submit button, with a progress indicator while [status] is Working, and the failure under it. */
@Composable
fun SubmitButton(label: String, status: AuthStatus, onClick: () -> Unit) {
    val working = status == AuthStatus.Working || status == AuthStatus.SignedIn
    Button(
        onClick = onClick,
        enabled = !working,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag(TestTags.AUTH_SUBMIT),
    ) {
        if (working) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(18.dp)
                    .testTag(TestTags.AUTH_PROGRESS),
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
    if (status is AuthStatus.Failed) {
        Text(
            text = status.error.message(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.AUTH_ERROR),
        )
    }
}
