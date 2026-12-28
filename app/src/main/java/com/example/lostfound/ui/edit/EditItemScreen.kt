package com.example.lostfound.ui.edit

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lostfound.R
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.toFields
import com.example.lostfound.ui.common.BackTopAppBar
import com.example.lostfound.ui.common.ConfirmDeleteDialog
import com.example.lostfound.ui.common.SavedDialog
import com.example.lostfound.ui.details.NotFoundMessage
import com.example.lostfound.ui.form.FormStep
import com.example.lostfound.ui.form.ItemForm
import com.example.lostfound.ui.form.ItemFormEvent
import com.example.lostfound.ui.form.ItemFormState
import com.example.lostfound.ui.theme.LostFoundTheme

/**
 * Stateful entry of Edit item. It leaves because of the state: [onSaved] once the save finished and the
 * dialog was closed ([FormStep.Done]), [onDeleted] once the item was deleted.
 */
@Composable
fun EditItemRoute(
    viewModel: EditItemViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val done = (state as? EditItemUiState.Editing)?.form?.step == FormStep.Done
    val deleted = state == EditItemUiState.Deleted
    LaunchedEffect(done, deleted) {
        if (done) onSaved()
        if (deleted) onDeleted()
    }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onEvent(EditItemEvent.Form(ItemFormEvent.PicturePicked(uri.toString())))
    }
    EditItemScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onPickPicture = { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
}

/** Edit item. Stateless: the form with the picture, the returned checkbox and Delete, and its two dialogs. */
@Composable
fun EditItemScreen(
    state: EditItemUiState,
    onEvent: (EditItemEvent) -> Unit,
    onBack: () -> Unit,
    onPickPicture: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { BackTopAppBar(title = stringResource(R.string.edit_item_title), onBack = onBack) },
    ) { padding ->
        when (state) {
            EditItemUiState.Loading, EditItemUiState.Deleted -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            EditItemUiState.NotFound -> NotFoundMessage(Modifier.padding(padding))
            is EditItemUiState.Editing -> ItemForm(
                form = state.form,
                onEvent = { onEvent(EditItemEvent.Form(it)) },
                onPickPicture = onPickPicture,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                showReturned = true,
                onDeleteClick = { onEvent(EditItemEvent.DeleteClicked) },
            )
        }
    }
    if (state is EditItemUiState.Editing) {
        if (state.form.step == FormStep.Saved) {
            SavedDialog(
                message = stringResource(R.string.saved_edit_message, state.form.fields.title.trim()),
                onDismiss = { onEvent(EditItemEvent.Form(ItemFormEvent.SavedDialogDismissed)) },
            )
        }
        if (state.confirmDelete) {
            ConfirmDeleteDialog(
                title = state.form.fields.title.trim(),
                onConfirm = { onEvent(EditItemEvent.DeleteConfirmed) },
                onDismiss = { onEvent(EditItemEvent.DeleteDismissed) },
            )
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EditItemPreview() {
    LostFoundTheme {
        EditItemScreen(
            state = EditItemUiState.Editing(ItemFormState(SampleItems.items[0].toFields())),
            onEvent = {},
            onBack = {},
            onPickPicture = {},
        )
    }
}
