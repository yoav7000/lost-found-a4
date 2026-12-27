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
    fun saveAndDismissAreNotFieldChanges() {
        val state = ItemFormState()
        assertNull(state.withFieldChange(ItemFormEvent.Save))
        assertNull(state.withFieldChange(ItemFormEvent.SavedDialogDismissed))
    }
}
