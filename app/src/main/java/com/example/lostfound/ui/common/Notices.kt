package com.example.lostfound.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.lostfound.R
import com.example.lostfound.data.AuthError
import com.example.lostfound.data.CredentialError
import com.example.lostfound.data.SyncError

/** The small notice that the app runs without Firebase: accounts and items stay on this phone. */
@Composable
fun OfflineNotice(modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.OFFLINE_NOTICE),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stringResource(R.string.offline_title), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.offline_message), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** A failed sync, with Retry and Dismiss. The items are still on the phone. */
@Composable
fun SyncErrorCard(error: SyncError, onRetry: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.SYNC_ERROR),
    ) {
        Column(Modifier.padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(error.message(), style = MaterialTheme.typography.bodyMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.dismiss)) }
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
fun SyncError.message(): String = when (this) {
    SyncError.Network -> stringResource(R.string.sync_error_network)
    SyncError.PermissionDenied -> stringResource(R.string.sync_error_permission)
    SyncError.Unknown -> stringResource(R.string.sync_error_unknown)
}

@Composable
fun AuthError.message(): String = when (this) {
    AuthError.WrongCredentials -> stringResource(R.string.auth_error_wrong_credentials)
    AuthError.EmailInUse -> stringResource(R.string.auth_error_email_in_use)
    AuthError.WeakPassword -> stringResource(R.string.auth_error_weak_password)
    AuthError.InvalidEmail -> stringResource(R.string.auth_error_invalid_email)
    AuthError.Network -> stringResource(R.string.auth_error_network)
    AuthError.Unknown -> stringResource(R.string.auth_error_unknown)
}

@Composable
fun CredentialError.message(): String = when (this) {
    CredentialError.Required -> stringResource(R.string.error_required)
    CredentialError.InvalidEmail -> stringResource(R.string.error_invalid_email)
    CredentialError.TooShort -> stringResource(R.string.error_password_too_short)
    CredentialError.Mismatch -> stringResource(R.string.error_password_mismatch)
}
