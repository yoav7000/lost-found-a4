package com.example.lostfound.ui.form

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.toFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ItemFormStateTest {

    @Test
    fun anEmptyHandleHasNoSavedForm() {
        assertNull(SavedStateHandle().readFormFields())
    }

    @Test
    fun aFormWithDateAndTimeSurvivesTheRoundTrip() {
        val handle = SavedStateHandle()
        val fields = SampleItems.items[1].toFields()
        handle.writeFormFields(fields)
        assertEquals(fields, handle.readFormFields())
    }

    @Test
    fun aFormWithoutDateAndTimeSurvivesTheRoundTrip() {
        val handle = SavedStateHandle()
        val fields = ItemFields(title = "Keys")
        handle.writeFormFields(fields)
        assertEquals(fields, handle.readFormFields())
    }

    @Test
    fun aFormWithAPictureSurvivesTheRoundTrip() {
        val handle = SavedStateHandle()
        val fields = SampleItems.items[0].toFields().copy(picture = "/data/pictures/a.jpg")
        handle.writeFormFields(fields)
        assertEquals(fields, handle.readFormFields())
    }

    @Test
    fun saveDismissAndPicturePickedAreNotFieldChanges() {
        val state = ItemFormState()
        assertNull(state.withFieldChange(ItemFormEvent.Save))
        assertNull(state.withFieldChange(ItemFormEvent.SavedDialogDismissed))
        assertNull(state.withFieldChange(ItemFormEvent.PicturePicked("content://media/1")))
    }

    @Test
    fun pictureImportStatesAndWhenSaveIsPossible() {
        val loading = ItemFormState().withPictureLoading()
        assertEquals(true, loading.pictureLoading)
        assertEquals(false, loading.canSave)

        val imported = loading.withPictureImported("/data/pictures/a.jpg")
        assertEquals("/data/pictures/a.jpg", imported.fields.picture)
        assertEquals(true, imported.canSave)

        val failed = loading.withPictureImported(null)
        assertEquals(true, failed.pictureError)
        assertNull(failed.fields.picture)

        assertEquals(false, ItemFormState(step = FormStep.Saving).canSave)
        assertEquals(false, ItemFormState(step = FormStep.Saved).canSave)
    }
}
