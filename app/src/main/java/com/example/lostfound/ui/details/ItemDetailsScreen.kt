package com.example.lostfound.ui.details

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lostfound.R
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SampleItems
import com.example.lostfound.ui.common.BackTopAppBar
import com.example.lostfound.ui.common.DateTimeText
import com.example.lostfound.ui.common.ItemPicture
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.common.timeText
import com.example.lostfound.ui.theme.LostFoundTheme

/** Stateful entry of the details screen. */
@Composable
fun ItemDetailsRoute(
    viewModel: ItemDetailsViewModel,
    onBack: () -> Unit,
    onEdit: (key: Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ItemDetailsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onEdit = { onEdit(viewModel.key) },
    )
}

/** Item details. Stateless: shows [state]; "Edit" in the top app bar asks to open Edit item. */
@Composable
fun ItemDetailsScreen(
    state: ItemDetailsUiState,
    onEvent: (ItemDetailsEvent) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            BackTopAppBar(
                title = stringResource(R.string.details_title),
                onBack = onBack,
                actions = {
                    if (state is ItemDetailsUiState.Content) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            ItemDetailsUiState.Loading -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            ItemDetailsUiState.NotFound -> NotFoundMessage(Modifier.padding(padding))
            is ItemDetailsUiState.Content -> DetailsContent(
                item = state.item,
                onToggleReturned = { onEvent(ItemDetailsEvent.ToggleReturned) },
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun DetailsContent(item: LostItem, onToggleReturned: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ItemPicture(
            picture = item.picture,
            modifier = Modifier
                .size(200.dp)
                .testTag(TestTags.DETAILS_PICTURE),
            contentDescription = stringResource(R.string.item_picture),
        )
        Text(
            text = item.title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .testTag(TestTags.DETAILS_TITLE),
        )
        ReturnedChip(item.isReturned, onToggleReturned)
        Column(Modifier.padding(top = 8.dp)) {
            DetailRow(stringResource(R.string.field_id), item.id)
            HorizontalDivider()
            DetailRow(stringResource(R.string.field_phone), item.phone)
            HorizontalDivider()
            DetailRow(stringResource(R.string.field_location_short), item.location)
            HorizontalDivider()
            DetailRow(stringResource(R.string.field_date), DateTimeText.date(item.date))
            HorizontalDivider()
            DetailRow(stringResource(R.string.field_time), timeText(item.time))
        }
    }
}

@Composable
private fun ReturnedChip(isReturned: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = isReturned,
        onClick = onClick,
        label = { Text(stringResource(if (isReturned) R.string.returned else R.string.not_returned)) },
        leadingIcon = {
            Icon(if (isReturned) Icons.Filled.CheckCircle else Icons.Filled.Info, contentDescription = null)
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        border = null,
        modifier = Modifier.testTag(TestTags.DETAILS_STATUS),
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    ListItem(
        overlineContent = { Text(label) },
        headlineContent = {
            if (value.isBlank()) {
                Text(stringResource(R.string.not_given), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(value)
            }
        },
    )
}

/** Shown when the route's key matches no item. */
@Composable
fun NotFoundMessage(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(TestTags.NOT_FOUND),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.not_found),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ItemDetailsPreview() {
    LostFoundTheme {
        ItemDetailsScreen(
            state = ItemDetailsUiState.Content(SampleItems.items[0]),
            onEvent = {},
            onBack = {},
            onEdit = {},
        )
    }
}
