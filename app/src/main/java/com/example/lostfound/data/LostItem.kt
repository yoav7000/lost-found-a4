package com.example.lostfound.data

import java.time.LocalDate
import java.time.LocalTime

/**
 * One reported item.
 *
 * [key] is the item's identity: the repository assigns it once and never changes it. Routes carry the key.
 * [id] is the visible id that the user types and may edit, so it is just another field.
 * [date] and [time] say when the item was lost or found.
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
)

/**
 * What the user typed or picked in the New item or Edit item form. Date and time are null until picked.
 */
data class ItemFields(
    val title: String = "",
    val id: String = "",
    val phone: String = "",
    val location: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val isReturned: Boolean = false,
)

fun LostItem.toFields() = ItemFields(title, id, phone, location, date, time, isReturned)
