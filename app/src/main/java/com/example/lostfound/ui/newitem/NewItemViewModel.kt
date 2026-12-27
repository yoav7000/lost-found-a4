package com.example.lostfound.ui.newitem

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.lostfound.LostFoundApplication
import com.example.lostfound.data.ItemErrors
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.validate
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemFormEvent
import com.example.lostfound.ui.form.ItemFormState
import com.example.lostfound.ui.form.readFormFields
import com.example.lostfound.ui.form.withFieldChange
import com.example.lostfound.ui.form.withPictureImported
import com.example.lostfound.ui.form.withPictureLoading
import com.example.lostfound.ui.form.writeFormFields
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * New item. The form's input lives in [SavedStateHandle], so it is still there after process death.
 *
 * A picked picture is copied into the app's storage by the repository (off the main thread) and the form
 * keeps the copy's path. Save validates; a valid form moves to [FormStep.Saving], is added to Room, and the
 * state moves to [FormStep.Saved] (the screen shows the dialog). Closing the dialog moves it to
 * [FormStep.Done], and only then does the screen leave. The upload to Firebase happens in the background.
 */
class NewItemViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ItemRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ItemFormState(fields = savedStateHandle.readFormFields() ?: ItemFields()))
    val uiState: StateFlow<ItemFormState> = _uiState.asStateFlow()

    fun onEvent(event: ItemFormEvent) {
        when (event) {
            ItemFormEvent.Save -> save()
            ItemFormEvent.SavedDialogDismissed -> _uiState.update { it.copy(step = FormStep.Done) }
            is ItemFormEvent.PicturePicked -> importPicture(event.uri)
            else -> {
                val changed = _uiState.value.withFieldChange(event) ?: return
                _uiState.value = changed
                savedStateHandle.writeFormFields(changed.fields)
            }
        }
    }

    private fun importPicture(uri: String) {
        if (_uiState.value.step != FormStep.Editing) return
        _uiState.update { it.withPictureLoading() }
        viewModelScope.launch {
            val path = try {
                repository.importPicture(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _uiState.update { it.withPictureImported(path) }
            savedStateHandle.writeFormFields(_uiState.value.fields)
        }
    }

    private fun save() {
        if (!_uiState.value.canSave) return
        _uiState.update { it.copy(step = FormStep.Saving) }
        viewModelScope.launch {
            val fields = _uiState.value.fields
            val errors = validate(fields, repository.items.first())
            if (!errors.isValid) {
                _uiState.update { it.copy(errors = errors, step = FormStep.Editing) }
                return@launch
            }
            repository.add(fields.copy(isReturned = false))
            _uiState.update { it.copy(errors = ItemErrors(), step = FormStep.Saved) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LostFoundApplication
                NewItemViewModel(createSavedStateHandle(), app.container.itemRepository)
            }
        }
    }
}
