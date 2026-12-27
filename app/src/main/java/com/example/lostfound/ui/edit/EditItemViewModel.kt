package com.example.lostfound.ui.edit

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
import com.example.lostfound.data.ItemErrors
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.toFields
import com.example.lostfound.data.validate
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemFormEvent
import com.example.lostfound.ui.form.ItemFormState
import com.example.lostfound.ui.form.readFormFields
import com.example.lostfound.ui.form.withFieldChange
import com.example.lostfound.ui.form.withPictureImported
import com.example.lostfound.ui.form.withPictureLoading
import com.example.lostfound.ui.form.writeFormFields
import com.example.lostfound.ui.navigation.EditItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface EditItemUiState {
    data object Loading : EditItemUiState

    /** No item has the route's key. */
    data object NotFound : EditItemUiState

    /** The form. [confirmDelete] shows the "delete this item?" dialog. */
    data class Editing(val form: ItemFormState, val confirmDelete: Boolean = false) : EditItemUiState

    /** The item was deleted: the screen goes back to the list. */
    data object Deleted : EditItemUiState
}

sealed interface EditItemEvent {
    /** A change, Save or the saved dialog closing, the same as on New item. */
    data class Form(val event: ItemFormEvent) : EditItemEvent
    data object DeleteClicked : EditItemEvent
    data object DeleteConfirmed : EditItemEvent
    data object DeleteDismissed : EditItemEvent
}

/**
 * Edit item. Reads the key from the route, fills the form from the repository the first time and from
 * [SavedStateHandle] after that (so edits survive process death). Every field can change, the id and the
 * picture too; the item keeps its key.
 */
class EditItemViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ItemRepository,
) : ViewModel() {

    private val key: Long = savedStateHandle.toRoute<EditItem>().key

    private val _uiState = MutableStateFlow<EditItemUiState>(EditItemUiState.Loading)
    val uiState: StateFlow<EditItemUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val item = repository.item(key).first()
            _uiState.value = if (item == null) {
                EditItemUiState.NotFound
            } else {
                val fields = savedStateHandle.readFormFields() ?: item.toFields().also { savedStateHandle.writeFormFields(it) }
                EditItemUiState.Editing(ItemFormState(fields))
            }
        }
    }

    fun onEvent(event: EditItemEvent) {
        val editing = _uiState.value as? EditItemUiState.Editing ?: return
        when (event) {
            is EditItemEvent.Form -> onFormEvent(editing, event.event)
            EditItemEvent.DeleteClicked -> _uiState.value = editing.copy(confirmDelete = true)
            EditItemEvent.DeleteDismissed -> _uiState.value = editing.copy(confirmDelete = false)
            EditItemEvent.DeleteConfirmed -> viewModelScope.launch {
                repository.delete(key)
                _uiState.value = EditItemUiState.Deleted
            }
        }
    }

    private fun onFormEvent(editing: EditItemUiState.Editing, event: ItemFormEvent) {
        val form = editing.form
        when (event) {
            ItemFormEvent.Save -> if (form.canSave) save(editing)
            ItemFormEvent.SavedDialogDismissed ->
                _uiState.value = editing.copy(form = form.copy(step = FormStep.Done))
            is ItemFormEvent.PicturePicked -> if (form.step == FormStep.Editing) importPicture(event.uri)
            else -> {
                val changed = form.withFieldChange(event) ?: return
                _uiState.value = editing.copy(form = changed)
                savedStateHandle.writeFormFields(changed.fields)
            }
        }
    }

    /** Copies a picked picture into the app's storage (off the main thread); the form keeps the copy's path. */
    private fun importPicture(uri: String) {
        updateForm { it.withPictureLoading() }
        viewModelScope.launch {
            val path = try {
                repository.importPicture(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            updateForm { it.withPictureImported(path) }
            (_uiState.value as? EditItemUiState.Editing)?.let { savedStateHandle.writeFormFields(it.form.fields) }
        }
    }

    private fun save(editing: EditItemUiState.Editing) {
        val fields = editing.form.fields
        _uiState.value = editing.copy(form = editing.form.copy(step = FormStep.Saving))
        viewModelScope.launch {
            val errors = validate(fields, repository.items.first(), editingKey = key)
            val current = _uiState.value as? EditItemUiState.Editing ?: return@launch
            _uiState.value = when {
                !errors.isValid -> current.copy(form = current.form.copy(errors = errors, step = FormStep.Editing))
                repository.update(key, fields) ->
                    current.copy(form = current.form.copy(errors = ItemErrors(), step = FormStep.Saved))
                else -> EditItemUiState.NotFound // deleted somewhere else meanwhile
            }
        }
    }

    private fun updateForm(change: (ItemFormState) -> ItemFormState) {
        val editing = _uiState.value as? EditItemUiState.Editing ?: return
        _uiState.value = editing.copy(form = change(editing.form))
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                EditItemViewModel(createSavedStateHandle(), app.container.itemRepository)
            }
        }
    }
}
