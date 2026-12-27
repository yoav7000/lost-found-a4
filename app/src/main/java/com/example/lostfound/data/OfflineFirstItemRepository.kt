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
 * and then a background sync, in [scope] on [ioDispatcher], sends the waiting changes to [remote] and
 * [pictureRemote] (push) and brings the user's changes from other phones into Room (pull). The sync runs
 * after every change, when a user signs in, and on [refresh]; one at a time. A failed sync keeps the local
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
    private val syncTimeoutMillis: Long = SYNC_TIMEOUT_MILLIS,
) : ItemRepository {

    private val syncLock = Mutex()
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

    override fun item(key: Long): Flow<LostItem?> = dao.observe(key).map { it?.toItem() }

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

    override suspend fun update(key: Long, fields: ItemFields): Boolean {
        val existing = withContext(ioDispatcher) { dao.get(key) }?.takeIf { !it.isDeleted } ?: return false
        val oldPicture = existing.pictureLocalPath ?: existing.pictureUrl
        val pictureChanged = fields.picture != oldPicture
        val withPicture = if (pictureChanged) {
            if (existing.pictureLocalPath != null) pictures.delete(existing.pictureLocalPath)
            existing.copy(
                pictureLocalPath = fields.picture,
                pictureUrl = if (fields.picture == null) null else existing.pictureUrl,
                pictureNeedsUpload = fields.picture != null,
            )
        } else {
            existing
        }
        val updated = withPicture.withFields(fields).copy(updatedAt = nextTime(existing.updatedAt), needsSync = true)
        withContext(ioDispatcher) { dao.update(updated) }
        refresh()
        return true
    }

    override suspend fun delete(key: Long): Boolean {
        val existing = withContext(ioDispatcher) { dao.get(key) }?.takeIf { !it.isDeleted } ?: return false
        // The local copy of the picture goes now; the row stays, hidden, until the delete reached Firestore.
        pictures.delete(existing.pictureLocalPath)
        withContext(ioDispatcher) {
            dao.update(
                existing.copy(
                    isDeleted = true,
                    needsSync = true,
                    pictureLocalPath = null,
                    updatedAt = nextTime(existing.updatedAt),
                ),
            )
        }
        refresh()
        return true
    }

    override suspend fun setReturned(key: Long, isReturned: Boolean) {
        val existing = withContext(ioDispatcher) { dao.get(key) }?.takeIf { !it.isDeleted } ?: return
        if (existing.isReturned == isReturned) return
        withContext(ioDispatcher) {
            dao.update(existing.copy(isReturned = isReturned, needsSync = true, updatedAt = nextTime(existing.updatedAt)))
        }
        refresh()
    }

    override suspend fun importPicture(source: String): String = pictures.import(source)

    override fun refresh() {
        scope.launch { sync() }
    }

    override fun dismissSyncError() {
        _syncStatus.update { it.copy(error = null) }
    }

    /** Push, then pull, for the signed-in user. One sync at a time; a failure becomes [syncStatus]. */
    suspend fun sync() {
        val uid = currentUser.value?.uid ?: return
        syncLock.withLock {
            if (currentUser.value?.uid != uid) return
            _syncStatus.update { it.copy(isSyncing = true) }
            try {
                withContext(ioDispatcher) {
                    withTimeout(syncTimeoutMillis) {
                        push(uid)
                        pull(uid)
                    }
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

    /** Sends every waiting change of [uid] to Firestore and Storage. */
    private suspend fun push(uid: String) {
        for (row in dao.pendingSync(uid)) {
            if (row.isDeleted) {
                remote.markDeleted(uid, row.remoteId, row.updatedAt)
                if (row.pictureUrl != null) {
                    try {
                        pictureRemote.delete(uid, row.remoteId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // The tombstone is written; a picture left behind online is not worth failing for.
                    }
                }
                dao.delete(row.itemKey)
                continue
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
    }

    /** Brings the documents of [uid] changed since the last pull into Room. */
    private suspend fun pull(uid: String) {
        val since = dao.lastPulledAt(uid) ?: 0L
        val changed = remote.changedSince(uid, since)
        for (item in changed) merge(uid, item)
        if (changed.isNotEmpty()) dao.setSyncMark(SyncMarkEntity(uid, changed.maxOf { it.updatedAt }))
    }

    private suspend fun merge(uid: String, item: RemoteItem) {
        val local = dao.getByRemoteId(item.remoteId)
        // A change made here that has not been sent yet, and is newer, wins; the next push sends it.
        if (local != null && local.needsSync && local.updatedAt >= item.updatedAt) return
        if (item.isDeleted) {
            if (local != null) {
                pictures.delete(local.pictureLocalPath)
                dao.delete(local.itemKey)
            }
            return
        }
        val url = item.pictureUrl?.takeIf { it.isNotBlank() }
        val keepLocalFile = local != null && local.pictureUrl == url && pictures.exists(local.pictureLocalPath)
        val localPath = when {
            keepLocalFile -> local?.pictureLocalPath
            url == null -> {
                pictures.delete(local?.pictureLocalPath)
                null
            }
            else -> {
                val downloaded = download(uid, item.remoteId)
                if (downloaded != null) pictures.delete(local?.pictureLocalPath)
                downloaded ?: local?.pictureLocalPath?.takeIf { pictures.exists(it) }
            }
        }
        val row = item.toEntity(ownerUid = uid, itemKey = local?.itemKey ?: 0, pictureLocalPath = localPath)
        if (local == null) dao.insert(row) else dao.update(row)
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
        const val SYNC_TIMEOUT_MILLIS = 30_000L

        private val NOTHING_TO_LOAD = LoadStates(
            refresh = LoadState.NotLoading(endOfPaginationReached = true),
            prepend = LoadState.NotLoading(endOfPaginationReached = true),
            append = LoadState.NotLoading(endOfPaginationReached = true),
        )
    }
}
