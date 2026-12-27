package com.example.lostfound.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import com.example.lostfound.R
import com.example.lostfound.data.FieldError

/**
 * The one field design of the app: an outlined text field with a label and a leading icon, and the error
 * under it. Every input field uses it, so they all look like the date field (which is a [PickerField]).
 */
@Composable
fun LabeledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: Painter,
    testTag: String,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = trailingIcon,
        readOnly = readOnly,
        enabled = enabled,
        visualTransformation = visualTransformation,
        isError = errorMessage != null,
        supportingText = if (errorMessage != null) {
            { Text(errorMessage) }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}

/**
 * The date and time fields: a read-only [LabeledField] that shows the picked value and has a trailing
 * button. Tapping the field or the button calls [onPick], which opens the picker.
 */
@Composable
fun PickerField(
    value: String,
    label: String,
    icon: Painter,
    pickDescription: String,
    onPick: () -> Unit,
    testTag: String,
    pickTestTag: String,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val currentOnPick by rememberUpdatedState(onPick)
    // A read-only text field has no click listener, so open the picker when a tap on the field ends.
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { if (it is PressInteraction.Release) currentOnPick() }
    }
    LabeledField(
        value = value,
        onValueChange = {},
        label = label,
        icon = icon,
        testTag = testTag,
        modifier = modifier,
        errorMessage = errorMessage,
        readOnly = true,
        enabled = enabled,
        interactionSource = interactionSource,
        trailingIcon = {
            IconButton(onClick = onPick, enabled = enabled, modifier = Modifier.testTag(pickTestTag)) {
                Icon(Icons.Filled.ArrowDropDown, contentDescription = pickDescription)
            }
        },
    )
}

@Composable
fun FieldError.message(): String = when (this) {
    FieldError.Required -> stringResource(R.string.error_required)
    FieldError.IdTaken -> stringResource(R.string.error_id_taken)
}
