package com.example.lostfound.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.lostfound.LostFoundApplication
import com.example.lostfound.data.AuthRepository
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SyncError
import com.example.lostfound.data.SyncStatus
import com.example.lostfound.data.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ItemListUiState {
    /**
     * The signed-in user's list. [isSyncing] shows a thin progress bar, [syncError] a message with Retry and
     * Dismiss, [offlineMode] the "Firebase is not set up" notice. The items themselves are [ItemListViewModel.pagedItems].
     */
    data class Content(
        val email: String,
        val offlineMode: Boolean,
        val isSyncing: Boolean = false,
        val syncError: SyncError? = null,
    ) : ItemListUiState

    /** Nobody is signed in (any more): the screen leaves for Login. */
    data object SignedOut : ItemListUiState
}

sealed interface ItemListEvent {
    data class ReturnedChanged(val key: Long, val isReturned: Boolean) : ItemListEvent

    /** "Sync now" in the top bar, or Retry on the sync error. */
    data object Refresh : ItemListEvent

    data object SyncErrorDismissed : ItemListEvent

    data object SignOut : ItemListEvent
}

/**
 * The items list. The items come from Room in pages ([pagedItems]); Room tells the pager after every
 * change, so the list redraws after a change on another screen or a sync. The rest of the screen is
 * [uiState]: the user, offline mode and the sync status.
 */
class ItemListViewModel(
    private val repository: ItemRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    /** The list's items, loaded in pages. A stream of pages rather than a value, so not part of [uiState]. */
    val pagedItems: Flow<PagingData<LostItem>> = repository.pagedItems.cachedIn(viewModelScope)

    val uiState: StateFlow<ItemListUiState> = combine(auth.currentUser, repository.syncStatus) { user, sync -> stateOf(user, sync) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            stateOf(auth.currentUser.value, repository.syncStatus.value),
        )

    private fun stateOf(user: User?, sync: SyncStatus): ItemListUiState =
        if (user == null) {
            ItemListUiState.SignedOut
        } else {
            ItemListUiState.Content(user.email, auth.offlineMode, sync.isSyncing, sync.error)
        }

    fun onEvent(event: ItemListEvent) {
        when (event) {
            is ItemListEvent.ReturnedChanged -> viewModelScope.launch {
                repository.setReturned(event.key, event.isReturned)
            }
            ItemListEvent.Refresh -> {
                repository.dismissSyncError()
                repository.refresh()
            }
            ItemListEvent.SyncErrorDismissed -> repository.dismissSyncError()
            ItemListEvent.SignOut -> viewModelScope.launch { auth.signOut() }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                ItemListViewModel(app.container.itemRepository, app.container.authRepository)
            }
        }
    }
}
