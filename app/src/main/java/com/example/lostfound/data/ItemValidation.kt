package com.example.lostfound.data

enum class FieldError { Required, IdTaken }

/** The errors to show under the form's fields. No errors means the form can be saved. */
data class ItemErrors(
    val title: FieldError? = null,
    val id: FieldError? = null,
    val date: FieldError? = null,
    val time: FieldError? = null,
) {
    val isValid: Boolean get() = title == null && id == null && date == null && time == null
}

/**
 * Checks a form before it is saved. [editingKey] is the key of the item being edited (null for a new item),
 * so an item may keep its own id. Ids are compared without surrounding spaces and ignoring case.
 */
fun validate(fields: ItemFields, items: List<LostItem>, editingKey: Long? = null): ItemErrors {
    val id = fields.id.trim()
    val idError = when {
        id.isEmpty() -> FieldError.Required
        items.any { it.key != editingKey && it.id.trim().equals(id, ignoreCase = true) } -> FieldError.IdTaken
        else -> null
    }
    return ItemErrors(
        title = if (fields.title.isBlank()) FieldError.Required else null,
        id = idError,
        date = if (fields.date == null) FieldError.Required else null,
        time = if (fields.time == null) FieldError.Required else null,
    )
}
