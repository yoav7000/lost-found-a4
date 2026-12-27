package com.example.lostfound.data.offline

import com.example.lostfound.data.ItemRemoteSource
import com.example.lostfound.data.RemoteItem

/**
 * The stand-in for Firestore in offline mode and in tests: each user's documents in memory. The sync code
 * runs against it exactly as against Firestore; Room still keeps the items across restarts.
 */
class InMemoryItemRemoteSource : ItemRemoteSource {

    private val lock = Any()
    private val documents = mutableMapOf<String, MutableMap<String, RemoteItem>>()

    /** The "server time": grows with every write. */
    private var writes = 0L

    override suspend fun upsert(ownerUid: String, item: RemoteItem) {
        synchronized(lock) { documents.getOrPut(ownerUid) { mutableMapOf() }[item.remoteId] = item.copy(syncedAt = ++writes) }
    }

    override suspend fun markDeleted(ownerUid: String, remoteId: String, updatedAt: Long) {
        synchronized(lock) {
            val userDocs = documents.getOrPut(ownerUid) { mutableMapOf() }
            val old = userDocs[remoteId]
            val tombstone = old?.copy(isDeleted = true, updatedAt = updatedAt, pictureUrl = null)
                ?: RemoteItem(remoteId, "", "", "", "", "", "", false, null, updatedAt, updatedAt, isDeleted = true)
            userDocs[remoteId] = tombstone.copy(syncedAt = ++writes)
        }
    }

    override suspend fun changedSince(ownerUid: String, since: Long): List<RemoteItem> = synchronized(lock) {
        documents[ownerUid].orEmpty().values.filter { it.syncedAt > since }.sortedBy { it.syncedAt }
    }

    /** Every document of the user, tombstones too (for tests). */
    fun documentsOf(ownerUid: String): List<RemoteItem> = synchronized(lock) {
        documents[ownerUid].orEmpty().values.toList()
    }
}
