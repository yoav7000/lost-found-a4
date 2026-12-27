package com.example.lostfound.testing

import com.example.lostfound.data.ItemRemoteSource
import com.example.lostfound.data.RemoteException
import com.example.lostfound.data.RemoteItem
import com.example.lostfound.data.SyncError
import com.example.lostfound.data.offline.InMemoryItemRemoteSource
import kotlinx.coroutines.awaitCancellation

/** An [ItemRemoteSource] that can be told to fail (like a phone without network) or to never answer. */
class ControllableRemote(val delegate: InMemoryItemRemoteSource = InMemoryItemRemoteSource()) : ItemRemoteSource {
    var failure: SyncError? = null
    var hang = false

    private suspend fun check() {
        if (hang) awaitCancellation()
        failure?.let { throw RemoteException(it) }
    }

    override suspend fun upsert(ownerUid: String, item: RemoteItem) {
        check()
        delegate.upsert(ownerUid, item)
    }

    override suspend fun markDeleted(ownerUid: String, remoteId: String, updatedAt: Long) {
        check()
        delegate.markDeleted(ownerUid, remoteId, updatedAt)
    }

    override suspend fun changedSince(ownerUid: String, since: Long): List<RemoteItem> {
        check()
        return delegate.changedSince(ownerUid, since)
    }
}
