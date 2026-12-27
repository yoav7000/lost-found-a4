package com.example.lostfound.screenshots

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.example.lostfound.data.FieldError
import com.example.lostfound.data.ItemErrors
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.toFields
import com.example.lostfound.ui.details.ItemDetailsScreen
import com.example.lostfound.ui.details.ItemDetailsUiState
import com.example.lostfound.ui.edit.EditItemScreen
import com.example.lostfound.ui.edit.EditItemUiState
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemFormState
import com.example.lostfound.ui.list.ItemListScreen
import com.example.lostfound.ui.list.ItemListUiState
import com.example.lostfound.ui.newitem.NewItemScreen
import com.example.lostfound.ui.theme.LostFoundTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Renders each stateless screen with fixed states, in light and dark, without an emulator. CI publishes the
 * PNGs on the "screenshots" branch. Method names have no underscores: the CI step keeps only the part of the
 * file name after the method name.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar",
        maxPercentDifference = 0.5,
    )

    private fun lightAndDark(name: String, content: @Composable () -> Unit) {
        paparazzi.snapshot("${name}_light") { LostFoundTheme(darkTheme = false) { content() } }
        paparazzi.snapshot("${name}_dark") { LostFoundTheme(darkTheme = true) { content() } }
    }

    private val newFields = ItemFields(
        title = "Keys on a red ring",
        id = "LF-2000",
        phone = "050-555-0000",
        location = "Parking lot B",
        date = LocalDate.of(2026, 12, 22),
        time = LocalTime.of(8, 30),
    )

    @Test
    fun itemsList() = lightAndDark("01_list") {
        ItemListScreen(ItemListUiState.Content(SampleItems.items), onEvent = {}, onItemClick = {}, onAddClick = {})
    }

    @Test
    fun itemsListEmpty() = lightAndDark("02_list_empty") {
        ItemListScreen(ItemListUiState.Content(emptyList()), onEvent = {}, onItemClick = {}, onAddClick = {})
    }

    @Test
    fun newItemEmpty() = lightAndDark("03_new_item_empty") {
        NewItemScreen(state = ItemFormState(), onEvent = {}, onBack = {})
    }

    @Test
    fun newItemFilled() = lightAndDark("04_new_item_filled") {
        NewItemScreen(state = ItemFormState(newFields), onEvent = {}, onBack = {})
    }

    @Test
    fun newItemErrors() = lightAndDark("05_new_item_errors") {
        NewItemScreen(
            state = ItemFormState(
                fields = ItemFields(id = "LF-1001"),
                errors = ItemErrors(FieldError.Required, FieldError.IdTaken, FieldError.Required, FieldError.Required),
            ),
            onEvent = {},
            onBack = {},
        )
    }

    @Test
    fun newItemSavedDialog() = lightAndDark("06_new_item_saved_dialog") {
        NewItemScreen(state = ItemFormState(newFields, step = FormStep.Saved), onEvent = {}, onBack = {})
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun datePicker() = lightAndDark("07_date_picker") {
        // The picker that DatePickerDialog shows, drawn on its own with a fixed selected day.
        val millis = LocalDate.of(2026, 12, 22).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            DatePicker(state = rememberDatePickerState(initialSelectedDateMillis = millis))
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun timePicker() = lightAndDark("08_time_picker") {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            TimePicker(
                state = rememberTimePickerState(initialHour = 8, initialMinute = 30, is24Hour = false),
                modifier = Modifier.padding(24.dp),
            )
        }
    }

    @Test
    fun itemDetails() = lightAndDark("09_details") {
        ItemDetailsScreen(ItemDetailsUiState.Content(SampleItems.items[0]), onEvent = {}, onBack = {}, onEdit = {})
    }

    @Test
    fun itemDetailsReturned() = lightAndDark("10_details_returned") {
        ItemDetailsScreen(
            ItemDetailsUiState.Content(SampleItems.items[1].copy(location = "")),
            onEvent = {},
            onBack = {},
            onEdit = {},
        )
    }

    @Test
    fun itemDetailsNotFound() = lightAndDark("11_details_not_found") {
        ItemDetailsScreen(ItemDetailsUiState.NotFound, onEvent = {}, onBack = {}, onEdit = {})
    }

    @Test
    fun editItem() = lightAndDark("12_edit") {
        EditItemScreen(EditItemUiState.Editing(ItemFormState(SampleItems.items[1].toFields())), onEvent = {}, onBack = {})
    }

    @Test
    fun editItemSavedDialog() = lightAndDark("13_edit_saved_dialog") {
        EditItemScreen(
            EditItemUiState.Editing(ItemFormState(SampleItems.items[1].toFields(), step = FormStep.Saved)),
            onEvent = {},
            onBack = {},
        )
    }

    @Test
    fun editItemConfirmDelete() = lightAndDark("14_edit_confirm_delete") {
        EditItemScreen(
            EditItemUiState.Editing(ItemFormState(SampleItems.items[1].toFields()), confirmDelete = true),
            onEvent = {},
            onBack = {},
        )
    }
}
