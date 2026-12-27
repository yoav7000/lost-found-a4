package com.example.lostfound.data

/**
 * An item as it is stored online: the Firestore document users/{ownerUid}/items/{remoteId}.
 * [date] and [time] are ISO text ("2026-12-10", "09:15"). A delete is kept as [isDeleted] = true (a
 * tombstone), so the user's other phones learn about it on their next sync.
 */
data class RemoteItem(
    val remoteId: String,
    val id: String,
    val title: String,
    val phone: String,
    val location: String,
    val date: String,
    val time: String,
    val isReturned: Boolean,
    val pictureUrl: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
)

/** The online copy of each user's items. Firestore, or an in-memory stand-in in offline mode. */
interface ItemRemoteSource {
    /** Creates or replaces the document of [item]. */
    suspend fun upsert(ownerUid: String, item: RemoteItem)

    /** Turns the document into a tombstone. */
    suspend fun markDeleted(ownerUid: String, remoteId: String, updatedAt: Long)

    /** Every document of the user changed after [since] (tombstones too), oldest change first. */
    suspend fun changedSince(ownerUid: String, since: Long): List<RemoteItem>
}

/** The online copy of the pictures. Firebase Storage, or an in-memory stand-in in offline mode. */
interface PictureRemoteStore {
    /** Uploads the local file as users/{ownerUid}/items/{remoteId}.jpg and returns its download URL. */
    suspend fun upload(ownerUid: String, remoteId: String, localPath: String): String

    /** The bytes of the picture of item [remoteId] (the file that [upload] wrote, from this or another phone). */
    suspend fun download(ownerUid: String, remoteId: String): ByteArray

    /** Deletes the picture; no error if there is none. */
    suspend fun delete(ownerUid: String, remoteId: String)
}

/** Picture files in the app's own storage. */
interface PictureStore {
    /** Copies a picked picture (content:// or file:// uri) into app storage, scaled down; returns the path. */
    suspend fun import(source: String): String

    /** Saves downloaded picture bytes as a new file; returns the path. */
    suspend fun save(bytes: ByteArray): String

    suspend fun delete(path: String?)

    fun exists(path: String?): Boolean
}

/** A remote call failed. [error] says why, in the words the list screen shows. */
class RemoteException(val error: SyncError, cause: Throwable? = null) : Exception(cause)
