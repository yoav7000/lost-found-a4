package com.example.lostfound.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.lostfound.LostFoundApplication
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.LostItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ItemListUiState {
    data object Loading : ItemListUiState

    /** Every item, in order. An empty list shows the "no items yet" hint. */
    data class Content(val items: List<LostItem>) : ItemListUiState
}

sealed interface ItemListEvent {
    data class ReturnedChanged(val key: Long, val isReturned: Boolean) : ItemListEvent
}

/** The items list. Follows the repository, so the list redraws after any change on another screen. */
class ItemListViewModel(private val repository: ItemRepository) : ViewModel() {

    val uiState: StateFlow<ItemListUiState> = repository.items
        .map<List<LostItem>, ItemListUiState> { ItemListUiState.Content(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ItemListUiState.Loading)

    fun onEvent(event: ItemListEvent) {
        when (event) {
            is ItemListEvent.ReturnedChanged -> viewModelScope.launch {
                repository.setReturned(event.key, event.isReturned)
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                ItemListViewModel(app.container.itemRepository)
            }
        }
    }
}
