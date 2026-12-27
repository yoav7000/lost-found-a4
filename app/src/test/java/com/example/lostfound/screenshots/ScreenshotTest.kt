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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePainter
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.example.lostfound.data.AuthError
import com.example.lostfound.data.CredentialError
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SyncError
import com.example.lostfound.ui.auth.AuthStatus
import com.example.lostfound.ui.login.LoginScreen
import com.example.lostfound.ui.login.LoginUiState
import com.example.lostfound.ui.signup.SignUpScreen
import com.example.lostfound.ui.signup.SignUpUiState
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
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
 *
 * Items with a picture show Coil's placeholder drawable here: a preview handler stands in for loading the
 * files, which do not exist in a JVM test.
 */
@OptIn(ExperimentalCoilApi::class)
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.Light.NoActionBar",
        maxPercentDifference = 0.5,
    )

    private val placeholderPictures = AsyncImagePreviewHandler { _, _ -> AsyncImagePainter.State.Loading(null) }

    private fun lightAndDark(name: String, content: @Composable () -> Unit) {
        paparazzi.snapshot("${name}_light") { themed(darkTheme = false, content) }
        paparazzi.snapshot("${name}_dark") { themed(darkTheme = true, content) }
    }

    @Composable
    private fun themed(darkTheme: Boolean, content: @Composable () -> Unit) {
        // Paparazzi does not set inspection mode, so Coil would try to load the (missing) files for real.
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides placeholderPictures,
        ) {
            LostFoundTheme(darkTheme = darkTheme) { content() }
        }
    }

    /** The sample items, the first two with a picture (a local file and a Storage URL). */
    private val itemsWithPictures: List<LostItem> = SampleItems.items.mapIndexed { index, item ->
        when (index) {
            0 -> item.copy(pictureLocalPath = "/data/user/0/com.example.lostfound/files/pictures/umbrella.jpg")
            1 -> item.copy(pictureUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/card.jpg")
            else -> item
        }
    }

    private val signedIn = ItemListUiState.Content(email = "test@example.com", offlineMode = false)

    /** Every page loaded: without explicit load states the list would keep showing "loading". */
    private val allLoaded = LoadStates(
        refresh = LoadState.NotLoading(endOfPaginationReached = true),
        prepend = LoadState.NotLoading(endOfPaginationReached = true),
        append = LoadState.NotLoading(endOfPaginationReached = true),
    )

    @Composable
    private fun pages(items: List<LostItem>) = flowOf(PagingData.from(items, sourceLoadStates = allLoaded)).collectAsLazyPagingItems()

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
        ItemListScreen(signedIn, pages(itemsWithPictures), onEvent = {}, onItemClick = {}, onAddClick = {})
    }

    @Test
    fun itemsListEmpty() = lightAndDark("02_list_empty") {
        ItemListScreen(signedIn, pages(emptyList()), onEvent = {}, onItemClick = {}, onAddClick = {})
    }

    @Test
    fun itemsListOffline() = lightAndDark("15_list_offline") {
        ItemListScreen(
            signedIn.copy(offlineMode = true),
            pages(itemsWithPictures),
            onEvent = {},
            onItemClick = {},
            onAddClick = {},
        )
    }

    @Test
    fun itemsListFirstPageLoading() = lightAndDark("16_list_loading") {
        // Before the first page arrives, the pages' refresh state is Loading.
        val loading = emptyFlow<PagingData<LostItem>>().collectAsLazyPagingItems()
        ItemListScreen(signedIn, loading, onEvent = {}, onItemClick = {}, onAddClick = {})
    }

    @Test
    fun itemsListLoadingMore() = lightAndDark("17_list_loading_more") {
        val appending = LoadStates(
            refresh = LoadState.NotLoading(endOfPaginationReached = false),
            prepend = LoadState.NotLoading(endOfPaginationReached = true),
            append = LoadState.Loading,
        )
        val items = flowOf(PagingData.from(itemsWithPictures, sourceLoadStates = appending)).collectAsLazyPagingItems()
        ItemListScreen(signedIn, items, onEvent = {}, onItemClick = {}, onAddClick = {})
    }

    @Test
    fun itemsListSyncingAndSyncError() = lightAndDark("18_list_sync_error") {
        ItemListScreen(
            signedIn.copy(isSyncing = true, syncError = SyncError.Network),
            pages(itemsWithPictures),
            onEvent = {},
            onItemClick = {},
            onAddClick = {},
        )
    }

    @Test
    fun login() = lightAndDark("19_login") {
        LoginScreen(LoginUiState(email = "test@example.com"), onEvent = {}, onSignUpClick = {})
    }

    @Test
    fun loginOfflineWithErrors() = lightAndDark("20_login_offline_errors") {
        LoginScreen(
            LoginUiState(email = "test.example.com", emailError = CredentialError.InvalidEmail, passwordError = CredentialError.Required, offlineMode = true),
            onEvent = {},
            onSignUpClick = {},
        )
    }

    @Test
    fun loginWorking() = lightAndDark("21_login_working") {
        LoginScreen(
            LoginUiState(email = "test@example.com", password = "secret123", status = AuthStatus.Working),
            onEvent = {},
            onSignUpClick = {},
        )
    }

    @Test
    fun loginWrongPassword() = lightAndDark("22_login_wrong_password") {
        LoginScreen(
            LoginUiState(email = "test@example.com", password = "wrong", status = AuthStatus.Failed(AuthError.WrongCredentials)),
            onEvent = {},
            onSignUpClick = {},
        )
    }

    @Test
    fun signUp() = lightAndDark("23_sign_up") {
        SignUpScreen(SignUpUiState(offlineMode = true), onEvent = {}, onBack = {})
    }

    @Test
    fun signUpErrors() = lightAndDark("24_sign_up_errors") {
        SignUpScreen(
            SignUpUiState(
                email = "test@example.com",
                password = "12345",
                confirmPassword = "12346",
                passwordError = CredentialError.TooShort,
                confirmError = CredentialError.Mismatch,
                status = AuthStatus.Failed(AuthError.EmailInUse),
            ),
            onEvent = {},
            onBack = {},
        )
    }

    @Test
    fun newItemEmpty() = lightAndDark("03_new_item_empty") {
        NewItemScreen(state = ItemFormState(), onEvent = {}, onBack = {}, onPickPicture = {})
    }

    @Test
    fun newItemFilled() = lightAndDark("04_new_item_filled") {
        NewItemScreen(state = ItemFormState(newFields), onEvent = {}, onBack = {}, onPickPicture = {})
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
            onPickPicture = {},
        )
    }

    @Test
    fun newItemSavedDialog() = lightAndDark("06_new_item_saved_dialog") {
        NewItemScreen(state = ItemFormState(newFields, step = FormStep.Saved), onEvent = {}, onBack = {}, onPickPicture = {})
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
        ItemDetailsScreen(ItemDetailsUiState.Content(itemsWithPictures[0]), onEvent = {}, onBack = {}, onEdit = {})
    }

    @Test
    fun itemDetailsReturned() = lightAndDark("10_details_returned") {
        ItemDetailsScreen(
            ItemDetailsUiState.Content(SampleItems.items[2].copy(location = "", isReturned = true)),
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
        EditItemScreen(EditItemUiState.Editing(ItemFormState(itemsWithPictures[1].toFields())), onEvent = {}, onBack = {}, onPickPicture = {})
    }

    @Test
    fun editItemSavedDialog() = lightAndDark("13_edit_saved_dialog") {
        EditItemScreen(
            EditItemUiState.Editing(ItemFormState(SampleItems.items[1].toFields(), step = FormStep.Saved)),
            onEvent = {},
            onBack = {},
            onPickPicture = {},
        )
    }

    @Test
    fun editItemConfirmDelete() = lightAndDark("14_edit_confirm_delete") {
        EditItemScreen(
            EditItemUiState.Editing(ItemFormState(SampleItems.items[1].toFields()), confirmDelete = true),
            onEvent = {},
            onBack = {},
            onPickPicture = {},
        )
    }

    @Test
    fun newItemPictureLoading() = lightAndDark("25_new_item_picture_loading") {
        NewItemScreen(state = ItemFormState(newFields, pictureLoading = true), onEvent = {}, onBack = {}, onPickPicture = {})
    }

    @Test
    fun newItemSavingWithPicture() = lightAndDark("26_new_item_saving") {
        NewItemScreen(
            state = ItemFormState(newFields.copy(picture = "/data/user/0/com.example.lostfound/files/pictures/keys.jpg"), step = FormStep.Saving),
            onEvent = {},
            onBack = {},
            onPickPicture = {},
        )
    }

    @Test
    fun editItemPictureError() = lightAndDark("27_edit_picture_error") {
        EditItemScreen(
            EditItemUiState.Editing(ItemFormState(SampleItems.items[0].toFields(), pictureError = true)),
            onEvent = {},
            onBack = {},
            onPickPicture = {},
        )
    }
}
