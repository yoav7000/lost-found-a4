package com.example.lostfound.ui.newitem

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lostfound.R
import com.example.lostfound.data.ItemFields
import com.example.lostfound.ui.common.BackTopAppBar
import com.example.lostfound.ui.common.SavedDialog
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemForm
import com.example.lostfound.ui.form.ItemFormEvent
import com.example.lostfound.ui.form.ItemFormState
import com.example.lostfound.ui.theme.LostFoundTheme

/**
 * Stateful entry of New item. Asks with an event, leaves because of the state: Save is only an event; the
 * screen calls [onDone] once the state reaches [FormStep.Done] (the item was saved and the dialog closed).
 */
@Composable
fun NewItemRoute(
    viewModel: NewItemViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.step) {
        if (state.step == FormStep.Done) onDone()
    }
    NewItemScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack)
}

/** New item. Stateless: the form, and the "saved" AlertDialog while [ItemFormState.step] is Saved. */
@Composable
fun NewItemScreen(
    state: ItemFormState,
    onEvent: (ItemFormEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { BackTopAppBar(title = stringResource(R.string.new_item_title), onBack = onBack) },
    ) { padding ->
        ItemForm(form = state, onEvent = onEvent, modifier = Modifier.padding(padding))
    }
    if (state.step == FormStep.Saved) {
        SavedDialog(
            message = stringResource(R.string.saved_new_message, state.fields.title.trim()),
            onDismiss = { onEvent(ItemFormEvent.SavedDialogDismissed) },
        )
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NewItemPreview() {
    LostFoundTheme {
        NewItemScreen(
            state = ItemFormState(ItemFields(title = "Keys on a red ring", id = "LF-2000")),
            onEvent = {},
            onBack = {},
        )
    }
}
