package com.example.lostfound.data

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.example.lostfound.data.local.ItemDao
import com.example.lostfound.data.local.ItemEntity
import com.example.lostfound.data.local.SyncMarkEntity
import com.example.lostfound.data.local.toEntity
import com.example.lostfound.data.local.toItem
import com.example.lostfound.data.local.toRemote
import com.example.lostfound.data.local.withFields
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

/**
 * Room first, online second.
 *
 * The screens read only from Room ([dao]). Every change is written to Room at once with `needsSync = true`,
 * and then a background sync, in [scope] on [ioDispatcher], brings the user's changes from other phones into
 * Room (pull) and sends the waiting changes to [remote] and [pictureRemote] (push). The sync runs after every change, when a user signs in, and on [refresh]; one at a time. A failed sync keeps the local
 * data, sets [syncStatus] and leaves the changes waiting for the next one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstItemRepository(
    private val dao: ItemDao,
    private val remote: ItemRemoteSource,
    private val pictureRemote: PictureRemoteStore,
    private val pictures: PictureStore,
    private val currentUser: StateFlow<User?>,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
    private val stepTimeoutMillis: Long = STEP_TIMEOUT_MILLIS,
) : ItemRepository {

    /** One sync at a time. */
    private val syncLock = Mutex()

    /** One read-change-write of a row at a time, by the user or by a sync. */
    private val rowLock = Mutex()

    private val _syncStatus = MutableStateFlow(SyncStatus())
    override val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    /** The last updatedAt handed out, so two changes in the same millisecond still get growing values. */
    private var lastTime = 0L

    init {
        // A user who signs in (or is still signed in when the app starts) gets their items from online.
        scope.launch {
            currentUser.map { it?.uid }.distinctUntilChanged().collectLatest { uid ->
                _syncStatus.value = SyncStatus()
                if (uid != null) sync()
            }
        }
    }

    override val items: Flow<List<LostItem>> = currentUser.flatMapLatest { user ->
        if (user == null) {
            flowOf(emptyList())
        } else {
            dao.observeAll(user.uid).map { rows -> rows.map { it.toItem() } }
        }
    }

    override val pagedItems: Flow<PagingData<LostItem>> = currentUser.flatMapLatest { user ->
        if (user == null) {
            // No pages to load. Explicit load states, so the list shows "empty" rather than "loading".
            flowOf(PagingData.from(emptyList(), sourceLoadStates = NOTHING_TO_LOAD))
        } else {
            Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) { dao.pagingSource(user.uid) }
                .flow
                .map { page -> page.map { it.toItem() } }
        }
    }

    override fun item(key: Long): Flow<LostItem?> = combine(currentUser, dao.observe(key)) { user, row ->
        row?.takeIf { it.ownerUid == user?.uid }?.toItem()
    }

    override suspend fun add(fields: ItemFields): LostItem {
        val user = currentUser.value ?: error("Nobody is signed in")
        val now = nextTime()
        val picture = fields.picture
        val row = ItemEntity(
            remoteId = UUID.randomUUID().toString(),
            ownerUid = user.uid,
            visibleId = "",
            title = "",
            phone = "",
            location = "",
            reportDate = "",
            reportTime = "",
            isReturned = false,
            pictureLocalPath = picture,
            pictureUrl = null,
            createdAt = now,
            updatedAt = now,
            needsSync = true,
            pictureNeedsUpload = picture != null,
        ).withFields(fields)
        val key = withContext(ioDispatcher) { dao.insert(row) }
        refresh()
        return row.copy(itemKey = key).toItem()
    }

    override suspend fun update(key: Long, fields: ItemFields): Boolean = changeRow(key) { row ->
        // The form's picture is new only if it is another file that exists. If a sync replaced the picture
        // while the form was open, the form still has the old, deleted file: then the row keeps its picture.
        val oldPicture = row.pictureLocalPath ?: row.pictureUrl
        val withPicture = if (fields.picture != oldPicture && pictures.exists(fields.picture)) {
            row.copy(pictureLocalPath = fields.picture, pictureNeedsUpload = true)
        } else {
            row
        }
        withPicture.withFields(fields)
    }

    /** The local copy of the picture goes now; the row stays, hidden, until the delete reached Firestore. */
    override suspend fun delete(key: Long): Boolean =
        changeRow(key) { it.copy(isDeleted = true, pictureLocalPath = null) }

    override suspend fun setReturned(key: Long, isReturned: Boolean) {
        changeRow(key) { it.copy(isReturned = isReturned) }
    }

    /**
     * Reads the signed-in user's row, applies [change] and writes it, waiting for the next sync. One at a
     * time ([rowLock]), so a sync can't write the row in between. A picture file that the row no longer uses
     * is deleted after the write. False if the user has no such item.
     */
    private suspend fun changeRow(key: Long, change: (ItemEntity) -> ItemEntity): Boolean {
        val found = withContext(ioDispatcher) {
            rowLock.withLock {
                val row = dao.get(key)?.takeIf { !it.isDeleted && it.ownerUid == currentUser.value?.uid }
                    ?: return@withContext false
                val changed = change(row)
                dao.update(changed.copy(needsSync = true, updatedAt = nextTime(row.updatedAt)))
                if (changed.pictureLocalPath != row.pictureLocalPath) pictures.delete(row.pictureLocalPath)
                true
            }
        }
        if (found) refresh()
        return found
    }

    override suspend fun importPicture(source: String): String = pictures.import(source)

    override fun refresh() {
        scope.launch { sync() }
    }

    override fun dismissSyncError() {
        _syncStatus.update { it.copy(error = null) }
    }

    /** Pull, then push, for the signed-in user. One sync at a time; a failure becomes [syncStatus]. */
    suspend fun sync() {
        val uid = currentUser.value?.uid ?: return
        syncLock.withLock {
            if (currentUser.value?.uid != uid) return
            _syncStatus.update { it.copy(isSyncing = true) }
            try {
                withContext(ioDispatcher) {
                    // Pull first: a newer change from another phone must win over an older one waiting here.
                    pull(uid)
                    push(uid)
                }
                _syncStatus.value = SyncStatus()
            } catch (e: TimeoutCancellationException) {
                _syncStatus.value = SyncStatus(error = SyncError.Network)
            } catch (e: CancellationException) {
                _syncStatus.update { it.copy(isSyncing = false) }
                throw e
            } catch (e: Exception) {
                _syncStatus.value = SyncStatus(error = (e as? RemoteException)?.error ?: SyncError.Unknown)
            }
        }
    }

    /**
     * Sends every waiting change of [uid] to Firestore and Storage. An item that the server refuses does not
     * stop the others; its error is thrown at the end. Without a network there is no point in going on.
     */
    private suspend fun push(uid: String) {
        var refused: RemoteException? = null
        for (row in dao.pendingSync(uid)) {
            try {
                withTimeout(stepTimeoutMillis) { push(uid, row) }
            } catch (e: RemoteException) {
                if (e.error == SyncError.Network) throw e
                if (refused == null) refused = e
            }
        }
        refused?.let { throw it }
    }

    private suspend fun push(uid: String, row: ItemEntity) {
        if (row.isDeleted) {
            remote.markDeleted(uid, row.remoteId, row.updatedAt)
            // pictureNeedsUpload too: an upload that was cut off may still have reached Storage.
            if (row.pictureUrl != null || row.pictureNeedsUpload) {
                try {
                    pictureRemote.delete(uid, row.remoteId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // The tombstone is written; a picture left behind online is not worth failing for.
                }
            }
            dao.delete(row.itemKey)
            return
        }
        var url = row.pictureUrl
        val localPath = row.pictureLocalPath
        if (row.pictureNeedsUpload && localPath != null) {
            url = pictureRemote.upload(uid, row.remoteId, localPath)
            dao.setPictureUrl(row.itemKey, url)
        }
        remote.upsert(uid, row.toRemote(url))
        dao.markSynced(row.itemKey, row.updatedAt)
    }

    /**
     * Brings the documents of [uid] that reached the server since the last pull into Room, oldest first. The
     * mark moves with each one, so a pull that is cut off goes on from there next time.
     */
    private suspend fun pull(uid: String) {
        val since = dao.lastPulledAt(uid) ?: 0L
        val changed = withTimeout(stepTimeoutMillis) { remote.changedSince(uid, since) }
        for (item in changed) {
            withTimeout(stepTimeoutMillis) { merge(uid, item) }
            dao.setSyncMark(SyncMarkEntity(uid, item.syncedAt))
        }
    }

    private suspend fun merge(uid: String, item: RemoteItem) {
        val local = dao.getByRemoteId(item.remoteId)
        // A change made here that has not been sent yet, and is newer, wins; the push sends it.
        if (local != null && local.needsSync && local.updatedAt >= item.updatedAt) return
        if (item.isDeleted) {
            if (local != null) {
                dao.delete(local.itemKey)
                pictures.delete(local.pictureLocalPath)
            }
            return
        }
        val url = item.pictureUrl?.takeIf { it.isNotBlank() }
        val oldPath = local?.pictureLocalPath?.takeIf { pictures.exists(it) }
        val newPath = when {
            url == null -> null
            url == local?.pictureUrl && oldPath != null -> oldPath
            else -> download(uid, item.remoteId) ?: oldPath
        }
        val row = item.toEntity(ownerUid = uid, itemKey = local?.itemKey ?: 0, pictureLocalPath = newPath)
        // The download can take a while. If the user changed the item meanwhile, their change is newer: keep it.
        val written = rowLock.withLock {
            val unchanged = dao.getByRemoteId(item.remoteId)?.updatedAt == local?.updatedAt
            if (unchanged) {
                if (local == null) dao.insert(row) else dao.update(row)
            }
            unchanged
        }
        val unused = if (written) oldPath else newPath
        if (oldPath != newPath) pictures.delete(unused)
    }

    /** Downloads a picture into app storage; null if that fails (the list then loads it from the URL). */
    private suspend fun download(uid: String, remoteId: String): String? = try {
        pictures.save(pictureRemote.download(uid, remoteId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    @Synchronized
    private fun nextTime(after: Long = 0L): Long {
        val next = maxOf(clock(), lastTime + 1, after + 1)
        lastTime = next
        return next
    }

    companion object {
        const val PAGE_SIZE = 20

        /** For the pull query and for each item, not for the whole sync: many pictures take longer. */
        const val STEP_TIMEOUT_MILLIS = 30_000L

        private val NOTHING_TO_LOAD = LoadStates(
            refresh = LoadState.NotLoading(endOfPaginationReached = true),
            prepend = LoadState.NotLoading(endOfPaginationReached = true),
            append = LoadState.NotLoading(endOfPaginationReached = true),
        )
    }
}
