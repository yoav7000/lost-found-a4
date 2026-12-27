package com.example.lostfound.ui.list

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lostfound.R
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SampleItems
import com.example.lostfound.ui.common.DateTimeText
import com.example.lostfound.ui.common.ItemPicture
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.theme.LostFoundTheme

/** Stateful entry of the list screen: collects the ViewModel's state and hands it to [ItemListScreen]. */
@Composable
fun ItemListRoute(
    viewModel: ItemListViewModel,
    onItemClick: (key: Long) -> Unit,
    onAddClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ItemListScreen(state = state, onEvent = viewModel::onEvent, onItemClick = onItemClick, onAddClick = onAddClick)
}

/**
 * The items list. Stateless: shows [state]; the checkbox goes to the ViewModel through [onEvent]; a row and
 * the "+" in the top app bar ask to navigate.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListScreen(
    state: ItemListUiState,
    onEvent: (ItemListEvent) -> Unit,
    onItemClick: (key: Long) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.list_title)) },
                actions = {
                    IconButton(onClick = onAddClick) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_item))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            )
        },
    ) { padding ->
        when (state) {
            ItemListUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            is ItemListUiState.Content -> if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.list_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.items, key = { it.key }) { item ->
                        ItemRow(
                            item = item,
                            onClick = { onItemClick(item.key) },
                            onReturnedChange = { onEvent(ItemListEvent.ReturnedChanged(item.key, it)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(
    item: LostItem,
    onClick: () -> Unit,
    onReturnedChange: (Boolean) -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.ITEM_ROW),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemPicture(
                Modifier
                    .size(56.dp)
                    .testTag(TestTags.LIST_PICTURE),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.item_id_label, item.id),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.item_when_label,
                        DateTimeText.date(item.date),
                        DateTimeText.time(item.time),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val description = stringResource(R.string.mark_returned, item.title)
                Checkbox(
                    checked = item.isReturned,
                    onCheckedChange = onReturnedChange,
                    modifier = Modifier.semantics { contentDescription = description },
                )
                Text(
                    text = stringResource(R.string.returned),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ItemListPreview() {
    LostFoundTheme {
        ItemListScreen(
            state = ItemListUiState.Content(SampleItems.items),
            onEvent = {},
            onItemClick = {},
            onAddClick = {},
        )
    }
}
