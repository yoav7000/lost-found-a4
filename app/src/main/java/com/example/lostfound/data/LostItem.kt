package com.example.lostfound.data

import java.time.LocalDate
import java.time.LocalTime

/**
 * One reported item.
 *
 * [key] is the item's identity on this phone: Room assigns it once and never changes it. Routes carry the key.
 * [id] is the visible id that the user types and may edit, so it is just another field.
 * [date] and [time] say when the item was lost or found.
 * [pictureLocalPath] is the picture's copy in the app's own storage, [pictureUrl] its online copy in
 * Firebase Storage. Either, both or neither may be set.
 */
data class LostItem(
    val key: Long,
    val id: String,
    val title: String,
    val phone: String,
    val location: String,
    val date: LocalDate,
    val time: LocalTime,
    val isReturned: Boolean = false,
    val pictureLocalPath: String? = null,
    val pictureUrl: String? = null,
) {
    /** What to show: the local copy if there is one, else the online one, else null (the placeholder). */
    val picture: String? get() = pictureLocalPath ?: pictureUrl
}

/**
 * What the user typed or picked in the New item or Edit item form. Date and time are null until picked.
 * [picture] is a file path in the app's storage (a picked picture is copied there at once), or the
 * item's online URL when it has no local copy, or null for no picture.
 */
data class ItemFields(
    val title: String = "",
    val id: String = "",
    val phone: String = "",
    val location: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val isReturned: Boolean = false,
    val picture: String? = null,
)

fun LostItem.toFields() = ItemFields(title, id, phone, location, date, time, isReturned, picture)
