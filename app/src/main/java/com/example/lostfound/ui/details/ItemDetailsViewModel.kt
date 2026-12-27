package com.example.lostfound.ui.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.example.lostfound.LostFoundApplication
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.LostItem
import com.example.lostfound.ui.navigation.ItemDetails
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ItemDetailsUiState {
    data object Loading : ItemDetailsUiState

    /** No item has this key (it was deleted, or the app restarted and the in-memory data is gone). */
    data object NotFound : ItemDetailsUiState

    data class Content(val item: LostItem) : ItemDetailsUiState
}

sealed interface ItemDetailsEvent {
    /** The status chip was tapped: flip the returned status. */
    data object ToggleReturned : ItemDetailsEvent
}

/**
 * Item details. The route carries only the item's key; this ViewModel reads it from [SavedStateHandle]
 * and follows that item, so the screen shows the new values after an edit.
 */
class ItemDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: ItemRepository,
) : ViewModel() {

    /** The item's key from the route. */
    val key: Long = savedStateHandle.toRoute<ItemDetails>().key

    val uiState: StateFlow<ItemDetailsUiState> = repository.item(key)
        .map { item -> if (item == null) ItemDetailsUiState.NotFound else ItemDetailsUiState.Content(item) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemDetailsUiState.Loading)

    fun onEvent(event: ItemDetailsEvent) {
        when (event) {
            ItemDetailsEvent.ToggleReturned -> {
                val item = (uiState.value as? ItemDetailsUiState.Content)?.item ?: return
                viewModelScope.launch { repository.setReturned(item.key, !item.isReturned) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                ItemDetailsViewModel(createSavedStateHandle(), app.container.itemRepository)
            }
        }
    }
}
