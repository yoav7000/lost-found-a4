package com.example.lostfound.ui.newitem

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.FieldError
import com.example.lostfound.data.InMemoryItemRepository
import com.example.lostfound.data.ItemErrors
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SampleItems
import com.example.lostfound.ui.MainDispatcherRule
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemFormEvent
import com.example.lostfound.ui.form.readFormFields
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class NewItemViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = InMemoryItemRepository(SampleItems.fields)
    private val handle = SavedStateHandle()
    private val viewModel = NewItemViewModel(handle, repository)
    private val day = LocalDate.of(2026, 12, 21)
    private val time = LocalTime.of(16, 45)

    private fun fillValidForm() {
        viewModel.onEvent(ItemFormEvent.TitleChanged("Red scarf"))
        viewModel.onEvent(ItemFormEvent.IdChanged("LF-2001"))
        viewModel.onEvent(ItemFormEvent.PhoneChanged("050-999-8888"))
        viewModel.onEvent(ItemFormEvent.LocationChanged("Lecture hall 3"))
        viewModel.onEvent(ItemFormEvent.DateChanged(day))
        viewModel.onEvent(ItemFormEvent.TimeChanged(time))
    }

    @Test
    fun startsWithAnEmptyFormAndNoErrors() {
        val state = viewModel.uiState.value
        assertEquals(ItemFields(), state.fields)
        assertEquals(ItemErrors(), state.errors)
        assertEquals(FormStep.Editing, state.step)
    }

    @Test
    fun everyFieldEventChangesTheFormAndIsKeptInSavedStateHandle() {
        fillValidForm()
        val expected = ItemFields("Red scarf", "LF-2001", "050-999-8888", "Lecture hall 3", day, time)
        assertEquals(expected, viewModel.uiState.value.fields)
        assertEquals(expected, handle.readFormFields())
    }

    @Test
    fun theFormIsRestoredFromSavedStateHandleAfterProcessDeath() {
        fillValidForm()
        // A new ViewModel with the same handle is what Android builds after the process was killed.
        val restored = NewItemViewModel(handle, repository)
        assertEquals(viewModel.uiState.value.fields, restored.uiState.value.fields)
    }

    @Test
    fun saveOfAnEmptyFormShowsEveryRequiredErrorAndSavesNothing() = runTest {
        viewModel.onEvent(ItemFormEvent.Save)

        val state = viewModel.uiState.value
        assertEquals(
            ItemErrors(FieldError.Required, FieldError.Required, FieldError.Required, FieldError.Required),
            state.errors,
        )
        assertEquals(FormStep.Editing, state.step)
        assertEquals(3, repository.items.first().size)
    }

    @Test
    fun anIdAnotherItemUsesIsRejected() = runTest {
        fillValidForm()
        viewModel.onEvent(ItemFormEvent.IdChanged("lf-1001"))
        viewModel.onEvent(ItemFormEvent.Save)

        assertEquals(ItemErrors(id = FieldError.IdTaken), viewModel.uiState.value.errors)
        assertEquals(FormStep.Editing, viewModel.uiState.value.step)
        assertEquals(3, repository.items.first().size)
    }

    @Test
    fun changingAFieldClearsOnlyThatFieldsError() {
        viewModel.onEvent(ItemFormEvent.Save)
        viewModel.onEvent(ItemFormEvent.TitleChanged("Red scarf"))
        assertNull(viewModel.uiState.value.errors.title)
        assertEquals(FieldError.Required, viewModel.uiState.value.errors.id)

        viewModel.onEvent(ItemFormEvent.DateChanged(day))
        assertNull(viewModel.uiState.value.errors.date)
        assertEquals(FieldError.Required, viewModel.uiState.value.errors.time)
    }

    @Test
    fun aValidSaveAddsTheItemAndShowsTheSavedDialog() = runTest {
        fillValidForm()
        viewModel.onEvent(ItemFormEvent.Save)

        assertEquals(FormStep.Saved, viewModel.uiState.value.step)
        assertEquals(ItemErrors(), viewModel.uiState.value.errors)
        val items = repository.items.first()
        assertEquals(4, items.size)
        val added = items.last()
        assertEquals(LostItem(added.key, "LF-2001", "Red scarf", "050-999-8888", "Lecture hall 3", day, time, false), added)
    }

    @Test
    fun closingTheSavedDialogMakesTheStateDoneSoTheScreenLeaves() = runTest {
        fillValidForm()
        viewModel.onEvent(ItemFormEvent.Save)
        viewModel.onEvent(ItemFormEvent.SavedDialogDismissed)
        assertEquals(FormStep.Done, viewModel.uiState.value.step)
    }

    @Test
    fun aSecondSaveWhileTheDialogShowsAddsNothingMore() = runTest {
        fillValidForm()
        viewModel.onEvent(ItemFormEvent.Save)
        viewModel.onEvent(ItemFormEvent.Save)
        assertEquals(4, repository.items.first().size)
    }
}
