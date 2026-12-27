package com.example.lostfound.ui.edit

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.FieldError
import com.example.lostfound.testing.FakeItemRepository
import com.example.lostfound.data.ItemErrors
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.toFields
import com.example.lostfound.ui.MainDispatcherRule
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemFormEvent
import com.example.lostfound.ui.form.ItemFormState
import com.example.lostfound.ui.form.readFormFields
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class EditItemViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeItemRepository(SampleItems.fields)
    private val bottle = SampleItems.items[2] // "Blue water bottle", not returned

    /** The SavedStateHandle that Navigation builds for the route EditItem(key). */
    private fun handleFor(key: Long) = SavedStateHandle(mapOf("key" to key))

    private fun EditItemViewModel.form(): ItemFormState = (uiState.value as EditItemUiState.Editing).form
    private fun EditItemViewModel.form(event: ItemFormEvent) = onEvent(EditItemEvent.Form(event))

    @Test
    fun loadsTheItemOfTheRoutesKeyIntoTheForm() {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        assertEquals(EditItemUiState.Editing(ItemFormState(bottle.toFields())), viewModel.uiState.value)
    }

    @Test
    fun anUnknownKeyIsNotFound() {
        val viewModel = EditItemViewModel(handleFor(999L), repository)
        assertEquals(EditItemUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun editsAreKeptInSavedStateHandleAndWinOverTheRepositoryAfterProcessDeath() {
        val handle = handleFor(bottle.key)
        val viewModel = EditItemViewModel(handle, repository)
        viewModel.form(ItemFormEvent.TitleChanged("Green water bottle"))
        assertEquals("Green water bottle", handle.readFormFields()?.title)

        val restored = EditItemViewModel(handle, repository)
        assertEquals("Green water bottle", restored.form().fields.title)
    }

    @Test
    fun savingEveryChangedFieldIncludingTheIdUpdatesTheSameItemAndShowsTheDialog() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        val day = LocalDate.of(2026, 12, 24)
        val time = LocalTime.of(7, 5)
        viewModel.form(ItemFormEvent.TitleChanged("Green water bottle"))
        viewModel.form(ItemFormEvent.IdChanged("LF-3003"))
        viewModel.form(ItemFormEvent.PhoneChanged("053-000-1111"))
        viewModel.form(ItemFormEvent.LocationChanged("Main entrance"))
        viewModel.form(ItemFormEvent.DateChanged(day))
        viewModel.form(ItemFormEvent.TimeChanged(time))
        viewModel.form(ItemFormEvent.ReturnedChanged(true))

        viewModel.form(ItemFormEvent.Save)

        assertEquals(FormStep.Saved, viewModel.form().step)
        val expected = LostItem(bottle.key, "LF-3003", "Green water bottle", "053-000-1111", "Main entrance", day, time, true)
        assertEquals(expected, repository.item(bottle.key).first())
        assertEquals(expected, repository.items.first()[2]) // same place in the list
        assertEquals(3, repository.items.first().size)
    }

    @Test
    fun closingTheSavedDialogMakesTheStateDone() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.form(ItemFormEvent.Save)
        assertEquals(FormStep.Saved, viewModel.form().step)
        viewModel.form(ItemFormEvent.SavedDialogDismissed)
        assertEquals(FormStep.Done, viewModel.form().step)
    }

    @Test
    fun theItemMayKeepItsOwnIdButNotTakeAnothers() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.form(ItemFormEvent.IdChanged(SampleItems.items[0].id))
        viewModel.form(ItemFormEvent.Save)
        assertEquals(ItemErrors(id = FieldError.IdTaken), viewModel.form().errors)
        assertEquals(FormStep.Editing, viewModel.form().step)
        assertEquals(bottle, repository.item(bottle.key).first())

        viewModel.form(ItemFormEvent.IdChanged(bottle.id))
        viewModel.form(ItemFormEvent.Save)
        assertEquals(FormStep.Saved, viewModel.form().step)
    }

    @Test
    fun aBlankTitleIsRejectedAndNothingIsSaved() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.form(ItemFormEvent.TitleChanged(" "))
        viewModel.form(ItemFormEvent.Save)
        assertEquals(ItemErrors(title = FieldError.Required), viewModel.form().errors)
        assertEquals(bottle, repository.item(bottle.key).first())
    }

    @Test
    fun deleteAsksFirstAndCancelKeepsTheItem() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.onEvent(EditItemEvent.DeleteClicked)
        assertTrue((viewModel.uiState.value as EditItemUiState.Editing).confirmDelete)

        viewModel.onEvent(EditItemEvent.DeleteDismissed)
        assertEquals(false, (viewModel.uiState.value as EditItemUiState.Editing).confirmDelete)
        assertEquals(bottle, repository.item(bottle.key).first())
    }

    @Test
    fun confirmingDeleteRemovesTheItemAndTheStateSaysDeleted() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.onEvent(EditItemEvent.DeleteClicked)
        viewModel.onEvent(EditItemEvent.DeleteConfirmed)

        assertEquals(EditItemUiState.Deleted, viewModel.uiState.value)
        assertNull(repository.item(bottle.key).first())
        assertEquals(2, repository.items.first().size)
    }

    @Test
    fun savingAnItemThatWasDeletedMeanwhileIsNotFound() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        repository.delete(bottle.key)
        viewModel.form(ItemFormEvent.Save)
        assertEquals(EditItemUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun changingThePictureSavesTheNewPath() = runTest {
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.form(ItemFormEvent.PicturePicked("content://media/picker/7"))
        assertEquals("/data/pictures/imported-1.jpg", viewModel.form().fields.picture)

        viewModel.form(ItemFormEvent.Save)

        assertEquals(FormStep.Saved, viewModel.form().step)
        assertEquals("/data/pictures/imported-1.jpg", repository.item(bottle.key).first()!!.pictureLocalPath)
    }

    @Test
    fun aPictureThatCannotBeReadShowsAnError() {
        repository.failPictureImport = true
        val viewModel = EditItemViewModel(handleFor(bottle.key), repository)
        viewModel.form(ItemFormEvent.PicturePicked("content://media/picker/broken"))
        assertTrue(viewModel.form().pictureError)
        assertNull(viewModel.form().fields.picture)
    }
}
