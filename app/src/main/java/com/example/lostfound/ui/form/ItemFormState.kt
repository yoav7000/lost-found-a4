package com.example.lostfound.ui.form

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.ItemErrors
import com.example.lostfound.data.ItemFields
import java.time.LocalDate
import java.time.LocalTime

/** Where a form is between "typing" and "leave the screen". The cases exclude each other. */
sealed interface FormStep {
    /** The user is filling in the form. */
    data object Editing : FormStep

    /** Save was accepted and the item is being written; the Save button shows a progress indicator. */
    data object Saving : FormStep

    /** The item was saved and the "saved" AlertDialog is showing. */
    data object Saved : FormStep

    /** The user closed the dialog: the screen should now leave. */
    data object Done : FormStep
}

/**
 * The state of the New item and Edit item forms. [errors] shows under the fields; it is set by a rejected
 * Save and each field's error clears when that field changes. [pictureLoading] is true while a picked
 * picture is copied into the app's storage; [pictureError] when that failed.
 */
data class ItemFormState(
    val fields: ItemFields = ItemFields(),
    val errors: ItemErrors = ItemErrors(),
    val step: FormStep = FormStep.Editing,
    val pictureLoading: Boolean = false,
    val pictureError: Boolean = false,
) {
    /** Save is possible while the user is editing and no picture is still being copied. */
    val canSave: Boolean get() = step == FormStep.Editing && !pictureLoading
}

/** What the user does in a form. New item uses these as they are; Edit item wraps them. */
sealed interface ItemFormEvent {
    data class TitleChanged(val title: String) : ItemFormEvent
    data class IdChanged(val id: String) : ItemFormEvent
    data class PhoneChanged(val phone: String) : ItemFormEvent
    data class LocationChanged(val location: String) : ItemFormEvent
    data class DateChanged(val date: LocalDate) : ItemFormEvent
    data class TimeChanged(val time: LocalTime) : ItemFormEvent
    data class ReturnedChanged(val isReturned: Boolean) : ItemFormEvent

    /** The photo picker returned this picture (a content:// uri). The ViewModel copies it into app storage. */
    data class PicturePicked(val uri: String) : ItemFormEvent

    /** Save was pressed. */
    data object Save : ItemFormEvent

    /** The user closed the "saved" dialog. */
    data object SavedDialogDismissed : ItemFormEvent
}

/**
 * Applies a field change to the form, and clears that field's error. Returns null for [ItemFormEvent.Save],
 * [ItemFormEvent.SavedDialogDismissed] and [ItemFormEvent.PicturePicked], which the ViewModels handle themselves.
 */
fun ItemFormState.withFieldChange(event: ItemFormEvent): ItemFormState? = when (event) {
    is ItemFormEvent.TitleChanged ->
        copy(fields = fields.copy(title = event.title), errors = errors.copy(title = null))
    is ItemFormEvent.IdChanged ->
        copy(fields = fields.copy(id = event.id), errors = errors.copy(id = null))
    is ItemFormEvent.PhoneChanged -> copy(fields = fields.copy(phone = event.phone))
    is ItemFormEvent.LocationChanged -> copy(fields = fields.copy(location = event.location))
    is ItemFormEvent.DateChanged ->
        copy(fields = fields.copy(date = event.date), errors = errors.copy(date = null))
    is ItemFormEvent.TimeChanged ->
        copy(fields = fields.copy(time = event.time), errors = errors.copy(time = null))
    is ItemFormEvent.ReturnedChanged -> copy(fields = fields.copy(isReturned = event.isReturned))
    is ItemFormEvent.PicturePicked, ItemFormEvent.Save, ItemFormEvent.SavedDialogDismissed -> null
}

/** The form while a picked picture is being copied. */
fun ItemFormState.withPictureLoading() = copy(pictureLoading = true, pictureError = false)

/** The form after the copy: the new picture's path, or the error if the copy failed (null). */
fun ItemFormState.withPictureImported(path: String?) = if (path == null) {
    copy(pictureLoading = false, pictureError = true)
} else {
    copy(fields = fields.copy(picture = path), pictureLoading = false, pictureError = false)
}

// The form's input in SavedStateHandle, so it survives process death as well as rotation. Every value is a
// String or a Boolean, which a Bundle can hold; dates and times are stored as ISO text ("2026-12-10", "09:15").
private const val TITLE = "form_title"
private const val ID = "form_id"
private const val PHONE = "form_phone"
private const val LOCATION = "form_location"
private const val DATE = "form_date"
private const val TIME = "form_time"
private const val RETURNED = "form_returned"
private const val PICTURE = "form_picture"

/** The form input saved earlier in this handle, or null when nothing was saved yet. */
fun SavedStateHandle.readFormFields(): ItemFields? {
    if (!contains(TITLE)) return null
    return ItemFields(
        title = get<String>(TITLE).orEmpty(),
        id = get<String>(ID).orEmpty(),
        phone = get<String>(PHONE).orEmpty(),
        location = get<String>(LOCATION).orEmpty(),
        date = get<String>(DATE)?.let(LocalDate::parse),
        time = get<String>(TIME)?.let(LocalTime::parse),
        isReturned = get<Boolean>(RETURNED) ?: false,
        picture = get<String>(PICTURE),
    )
}

fun SavedStateHandle.writeFormFields(fields: ItemFields) {
    set(TITLE, fields.title)
    set(ID, fields.id)
    set(PHONE, fields.phone)
    set(LOCATION, fields.location)
    set(DATE, fields.date?.toString())
    set(TIME, fields.time?.toString())
    set(RETURNED, fields.isReturned)
    set(PICTURE, fields.picture)
}
