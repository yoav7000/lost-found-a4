package com.example.lostfound.data

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The signed-in user's items. Screens never see how they are stored: [OfflineFirstItemRepository] reads
 * them from Room and keeps Room in sync with the online copy in the background.
 *
 * Every lookup and change goes by the item's [LostItem.key], never by its visible id. With no user signed
 * in there are no items.
 */
interface ItemRepository {
    /** Every item of the signed-in user, newest report first. Emits a new list after every change. */
    val items: Flow<List<LostItem>>

    /** The same items, loaded in pages for the list screen. */
    val pagedItems: Flow<PagingData<LostItem>>

    /** Whether a background sync is running, and how the last one failed. */
    val syncStatus: StateFlow<SyncStatus>

    /** The item with this key, or null when there is none (or it was deleted). */
    fun item(key: Long): Flow<LostItem?>

    /** Adds a new item and returns it with its new key. [fields] must have a date and a time. */
    suspend fun add(fields: ItemFields): LostItem

    /** Replaces every field of the item with this key; the key never changes. False if there is no such item. */
    suspend fun update(key: Long, fields: ItemFields): Boolean

    /** Removes the item with this key. False if there is no such item. */
    suspend fun delete(key: Long): Boolean

    suspend fun setReturned(key: Long, isReturned: Boolean)

    /**
     * Copies a picture the user picked (a content:// or file:// uri) into the app's own storage, scaled
     * down, and returns the copy's path. Runs off the main thread. Throws if the picture can't be read.
     */
    suspend fun importPicture(source: String): String

    /** Starts a background sync with the online copy now. */
    fun refresh()

    /** Forgets the last sync error, after the user closed its message. */
    fun dismissSyncError()
}

data class SyncStatus(val isSyncing: Boolean = false, val error: SyncError? = null)

/** Why a sync failed. The list screen shows a message for each. */
enum class SyncError { Network, PermissionDenied, Unknown }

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
    pictureLocalPath = picture,
)
