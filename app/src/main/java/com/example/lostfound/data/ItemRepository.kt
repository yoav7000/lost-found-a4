package com.example.lostfound.data

import kotlinx.coroutines.flow.Flow

/**
 * Where the items live. Screens never see how they are stored: in A3 it is [InMemoryItemRepository];
 * in A4 a database can implement the same interface without the ViewModels changing.
 *
 * Every lookup and change goes by the item's [LostItem.key], never by its visible id.
 */
interface ItemRepository {
    /** Every item, in the order they were added. Emits a new list after every change. */
    val items: Flow<List<LostItem>>

    /** The item with this key, or null when there is none (or it was deleted). */
    fun item(key: Long): Flow<LostItem?>

    /** Adds a new item at the end and returns it with its new key. [fields] must have a date and a time. */
    suspend fun add(fields: ItemFields): LostItem

    /** Replaces every field of the item with this key; the key never changes. False if there is no such item. */
    suspend fun update(key: Long, fields: ItemFields): Boolean

    /** Removes the item with this key. False if there is no such item. */
    suspend fun delete(key: Long): Boolean

    suspend fun setReturned(key: Long, isReturned: Boolean)
}

/**
 * Turns validated form input into an item. Text is trimmed. Call only after [validate] passed, which
 * makes sure that the date and the time were picked.
 */
fun ItemFields.toItem(key: Long) = LostItem(
    key = key,
    id = id.trim(),
    title = title.trim(),
    phone = phone.trim(),
    location = location.trim(),
    date = requireNotNull(date) { "An item needs a date" },
    time = requireNotNull(time) { "An item needs a time" },
    isReturned = isReturned,
)
