package com.example.lostfound.testing

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SyncStatus
import com.example.lostfound.data.toItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * An in-memory [ItemRepository] for the ViewModel tests (A3's in-memory repository, plus pages, a sync
 * status and picture import). Items stay in the order they were added.
 */
class FakeItemRepository(initial: List<ItemFields> = emptyList()) : ItemRepository {

    private var nextKey = 1L
    private val _items = MutableStateFlow(initial.map { it.toItem(nextKey++) })
    private val _syncStatus = MutableStateFlow(SyncStatus())

    override val items: StateFlow<List<LostItem>> = _items.asStateFlow()
    override val pagedItems: Flow<PagingData<LostItem>> = _items.map { PagingData.from(it, sourceLoadStates = ALL_LOADED) }
    override val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    /** How many times [refresh] was called. */
    var refreshCount = 0
        private set

    /** The sources passed to [importPicture]. */
    val importedSources = mutableListOf<String>()

    /** Makes [importPicture] fail, as for a file that is not a picture. */
    var failPictureImport = false

    override fun item(key: Long): Flow<LostItem?> =
        _items.map { list -> list.firstOrNull { it.key == key } }.distinctUntilChanged()

    override suspend fun add(fields: ItemFields): LostItem {
        val item = fields.toItem(nextKey++)
        _items.update { it + item }
        return item
    }

    override suspend fun update(key: Long, fields: ItemFields): Boolean {
        if (_items.value.none { it.key == key }) return false
        val updated = fields.toItem(key)
        _items.update { list -> list.map { if (it.key == key) updated else it } }
        return true
    }

    override suspend fun delete(key: Long): Boolean {
        if (_items.value.none { it.key == key }) return false
        _items.update { list -> list.filterNot { it.key == key } }
        return true
    }

    override suspend fun setReturned(key: Long, isReturned: Boolean) {
        _items.update { list -> list.map { if (it.key == key) it.copy(isReturned = isReturned) else it } }
    }

    override suspend fun importPicture(source: String): String {
        if (failPictureImport) throw IllegalArgumentException("Not a picture: $source")
        importedSources += source
        return "/data/pictures/imported-${importedSources.size}.jpg"
    }

    override fun refresh() {
        refreshCount++
    }

    override fun dismissSyncError() {
        _syncStatus.update { it.copy(error = null) }
    }

    fun setSyncStatus(status: SyncStatus) {
        _syncStatus.value = status
    }

    private companion object {
        /** A static list has nothing more to load; without explicit load states a presenter waits forever. */
        val ALL_LOADED = LoadStates(
            refresh = LoadState.NotLoading(endOfPaginationReached = true),
            prepend = LoadState.NotLoading(endOfPaginationReached = true),
            append = LoadState.NotLoading(endOfPaginationReached = true),
        )
    }
}
