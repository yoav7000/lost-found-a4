package com.example.lostfound.data.firebase

import com.example.lostfound.data.ItemRemoteSource
import com.example.lostfound.data.RemoteItem
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/** Each user's items in Firestore, at users/{uid}/items/{remoteId}. */
class FirestoreItemRemoteSource(private val db: FirebaseFirestore) : ItemRemoteSource {

    private fun items(ownerUid: String) = db.collection("users").document(ownerUid).collection("items")

    override suspend fun upsert(ownerUid: String, item: RemoteItem) = firebaseCall {
        items(ownerUid).document(item.remoteId).set(item.toMap()).await()
        Unit
    }

    override suspend fun markDeleted(ownerUid: String, remoteId: String, updatedAt: Long) = firebaseCall {
        items(ownerUid).document(remoteId)
            .set(
                mapOf(
                    "isDeleted" to true,
                    "updatedAt" to updatedAt,
                    "syncedAt" to FieldValue.serverTimestamp(),
                    "pictureUrl" to "",
                ),
                SetOptions.merge(),
            )
            .await()
        Unit
    }

    /** Asks the server, not Firestore's own cache, so a phone without network gets an error and not old data. */
    override suspend fun changedSince(ownerUid: String, since: Long): List<RemoteItem> = firebaseCall {
        items(ownerUid)
            .whereGreaterThan("syncedAt", since.microsToTimestamp())
            .orderBy("syncedAt", Query.Direction.ASCENDING)
            .get(Source.SERVER)
            .await()
            .documents
            .mapNotNull { it.toRemoteItem() }
    }

    private fun RemoteItem.toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "title" to title,
        "phone" to phone,
        "location" to location,
        "date" to date,
        "time" to time,
        "isReturned" to isReturned,
        "pictureUrl" to pictureUrl.orEmpty(),
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "isDeleted" to isDeleted,
        "syncedAt" to FieldValue.serverTimestamp(),
    )

    private fun DocumentSnapshot.toRemoteItem(): RemoteItem? {
        val updatedAt = getLong("updatedAt") ?: return null
        val syncedAt = getTimestamp("syncedAt") ?: return null
        val isDeleted = getBoolean("isDeleted") ?: false
        val date = getString("date")
        val time = getString("time")
        // A document without a date or time (not written by this app) is skipped, unless it is a tombstone.
        if (!isDeleted && (date.isNullOrBlank() || time.isNullOrBlank())) return null
        return RemoteItem(
            remoteId = id,
            id = getString("id").orEmpty(),
            title = getString("title").orEmpty(),
            phone = getString("phone").orEmpty(),
            location = getString("location").orEmpty(),
            date = date.orEmpty(),
            time = time.orEmpty(),
            isReturned = getBoolean("isReturned") ?: false,
            pictureUrl = getString("pictureUrl")?.takeIf { it.isNotBlank() },
            createdAt = getLong("createdAt") ?: updatedAt,
            updatedAt = updatedAt,
            isDeleted = isDeleted,
            syncedAt = syncedAt.toMicros(),
        )
    }

    // Firestore keeps timestamps in microseconds; Room keeps them as one Long.
    private fun Timestamp.toMicros(): Long = seconds * 1_000_000 + nanoseconds / 1_000

    private fun Long.microsToTimestamp() = Timestamp(this / 1_000_000, (this % 1_000_000).toInt() * 1_000)
}
