package com.example.lostfound.ui.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lostfound.R
import com.example.lostfound.ui.common.DateTimeText
import com.example.lostfound.ui.common.ItemDatePickerDialog
import com.example.lostfound.ui.common.ItemPicture
import com.example.lostfound.ui.common.ItemTimePickerDialog
import com.example.lostfound.ui.common.LabeledField
import com.example.lostfound.ui.common.PickerField
import com.example.lostfound.ui.common.TestTags

/**
 * The form shared by New item and Edit item. Stateless: it shows [form] and sends every change through
 * [onEvent]. [showReturned] adds the returned checkbox and [onDeleteClick] the Delete button (Edit only).
 *
 * Whether a picker is open is only this composable's business (it is not data and not a message), so it is
 * kept here with rememberSaveable; the picked value goes to the ViewModel as an event.
 */
@Composable
fun ItemForm(
    form: ItemFormState,
    onEvent: (ItemFormEvent) -> Unit,
    modifier: Modifier = Modifier,
    showReturned: Boolean = false,
    onDeleteClick: (() -> Unit)? = null,
) {
    val fields = form.fields
    val errors = form.errors
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ItemPicture(
            modifier = Modifier
                .size(96.dp)
                .align(Alignment.CenterHorizontally),
            contentDescription = stringResource(R.string.item_picture),
        )
        LabeledField(
            value = fields.title,
            onValueChange = { onEvent(ItemFormEvent.TitleChanged(it)) },
            label = stringResource(R.string.field_title),
            icon = rememberVectorPainter(Icons.Filled.Create),
            testTag = TestTags.FIELD_TITLE,
            error = errors.title,
            capitalization = KeyboardCapitalization.Sentences,
        )
        LabeledField(
            value = fields.id,
            onValueChange = { onEvent(ItemFormEvent.IdChanged(it)) },
            label = stringResource(R.string.field_id),
            icon = rememberVectorPainter(Icons.Filled.AccountBox),
            testTag = TestTags.FIELD_ID,
            error = errors.id,
            capitalization = KeyboardCapitalization.Characters,
        )
        LabeledField(
            value = fields.phone,
            onValueChange = { onEvent(ItemFormEvent.PhoneChanged(it)) },
            label = stringResource(R.string.field_phone),
            icon = rememberVectorPainter(Icons.Filled.Phone),
            testTag = TestTags.FIELD_PHONE,
            keyboardType = KeyboardType.Phone,
        )
        LabeledField(
            value = fields.location,
            onValueChange = { onEvent(ItemFormEvent.LocationChanged(it)) },
            label = stringResource(R.string.field_location),
            icon = rememberVectorPainter(Icons.Filled.LocationOn),
            testTag = TestTags.FIELD_LOCATION,
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        )
        PickerField(
            value = DateTimeText.date(fields.date),
            label = stringResource(R.string.field_date),
            icon = rememberVectorPainter(Icons.Filled.DateRange),
            pickDescription = stringResource(R.string.pick_date),
            onPick = { pickingDate = true },
            testTag = TestTags.FIELD_DATE,
            pickTestTag = TestTags.PICK_DATE,
            error = errors.date,
        )
        PickerField(
            value = DateTimeText.time(fields.time),
            label = stringResource(R.string.field_time),
            icon = painterResource(R.drawable.ic_schedule),
            pickDescription = stringResource(R.string.pick_time),
            onPick = { pickingTime = true },
            testTag = TestTags.FIELD_TIME,
            pickTestTag = TestTags.PICK_TIME,
            error = errors.time,
        )
        if (showReturned) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.FIELD_RETURNED)
                    .toggleable(
                        value = fields.isReturned,
                        role = Role.Checkbox,
                        onValueChange = { onEvent(ItemFormEvent.ReturnedChanged(it)) },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = fields.isReturned, onCheckedChange = null)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.returned), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Spacer(Modifier.size(4.dp))
        Button(onClick = { onEvent(ItemFormEvent.Save) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.save))
        }
        if (onDeleteClick != null) {
            OutlinedButton(
                onClick = onDeleteClick,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.delete))
            }
        }
    }

    if (pickingDate) {
        ItemDatePickerDialog(
            initial = fields.date,
            onConfirm = {
                pickingDate = false
                onEvent(ItemFormEvent.DateChanged(it))
            },
            onDismiss = { pickingDate = false },
        )
    }
    if (pickingTime) {
        ItemTimePickerDialog(
            initial = fields.time,
            onConfirm = {
                pickingTime = false
                onEvent(ItemFormEvent.TimeChanged(it))
            },
            onDismiss = { pickingTime = false },
        )
    }
}
