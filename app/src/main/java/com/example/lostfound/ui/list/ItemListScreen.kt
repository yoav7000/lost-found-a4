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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.example.lostfound.R
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SampleItems
import com.example.lostfound.ui.common.DateTimeText
import com.example.lostfound.ui.common.ItemPicture
import com.example.lostfound.ui.common.OfflineNotice
import com.example.lostfound.ui.common.SyncErrorCard
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.common.timeText
import com.example.lostfound.ui.theme.LostFoundTheme
import kotlinx.coroutines.flow.flowOf

/**
 * Stateful entry of the list screen: collects the ViewModel's state and pages and hands them to
 * [ItemListScreen]. Leaves for Login because of the state ([ItemListUiState.SignedOut]).
 */
@Composable
fun ItemListRoute(
    viewModel: ItemListViewModel,
    onItemClick: (key: Long) -> Unit,
    onAddClick: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items = viewModel.pagedItems.collectAsLazyPagingItems()
    LaunchedEffect(state) {
        if (state == ItemListUiState.SignedOut) onSignedOut()
    }
    ItemListScreen(
        state = state,
        items = items,
        onEvent = viewModel::onEvent,
        onItemClick = onItemClick,
        onAddClick = onAddClick,
    )
}

/**
 * The items list. Stateless: shows [state] and the pages in [items]; the checkbox, sync and sign out go to
 * the ViewModel through [onEvent]; a row and the "+" in the top app bar ask to navigate.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemListScreen(
    state: ItemListUiState,
    items: LazyPagingItems<LostItem>,
    onEvent: (ItemListEvent) -> Unit,
    onItemClick: (key: Long) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = state as? ItemListUiState.Content
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.list_title)) },
                actions = {
                    IconButton(onClick = { onEvent(ItemListEvent.Refresh) }, enabled = content?.isSyncing == false) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.sync_now))
                    }
                    IconButton(onClick = onAddClick) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_item))
                    }
                    IconButton(onClick = { onEvent(ItemListEvent.SignOut) }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = stringResource(R.string.sign_out))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (content?.isSyncing == true) {
                LinearProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.SYNC_PROGRESS),
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
            if (content != null && (content.offlineMode || content.syncError != null)) {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (content.offlineMode) OfflineNotice()
                    content.syncError?.let { error ->
                        SyncErrorCard(
                            error = error,
                            onRetry = { onEvent(ItemListEvent.Refresh) },
                            onDismiss = { onEvent(ItemListEvent.SyncErrorDismissed) },
                        )
                    }
                }
            }
            ItemPages(
                pages = items,
                onEvent = onEvent,
                onItemClick = onItemClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The pages: a progress indicator for the first page, the rows, and a progress row while more load. */
@Composable
private fun ItemPages(
    pages: LazyPagingItems<LostItem>,
    onEvent: (ItemListEvent) -> Unit,
    onItemClick: (key: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val refreshing = pages.loadState.refresh is LoadState.Loading
    when {
        pages.itemCount == 0 && refreshing -> Box(
            modifier = modifier
                .fillMaxSize()
                .testTag(TestTags.LIST_LOADING),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        pages.itemCount == 0 -> Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.list_empty),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        else -> LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag(TestTags.ITEM_LIST),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(count = pages.itemCount, key = pages.itemKey { it.key }) { index ->
                val item = pages[index]
                if (item != null) {
                    ItemRow(
                        item = item,
                        onClick = { onItemClick(item.key) },
                        onReturnedChange = { onEvent(ItemListEvent.ReturnedChanged(item.key, it)) },
                    )
                }
            }
            if (pages.loadState.append is LoadState.Loading) {
                item(key = "append_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag(TestTags.APPEND_LOADING),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(32.dp))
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
                picture = item.picture,
                modifier = Modifier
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
                        timeText(item.time),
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
                    // Not for TalkBack: the card would read "Returned" for every item. The checkbox says it.
                    modifier = Modifier.clearAndSetSemantics {},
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
            state = ItemListUiState.Content(email = "test@example.com", offlineMode = true),
            items = flowOf(PagingData.from(SampleItems.items)).collectAsLazyPagingItems(),
            onEvent = {},
            onItemClick = {},
            onAddClick = {},
        )
    }
}
