package com.example.lostfound.testing

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.lostfound.data.local.ItemDao
import com.example.lostfound.data.local.ItemEntity
import com.example.lostfound.data.local.SyncMarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** [ItemDao] over a list in memory, with the same filters and order as the Room queries. */
class FakeItemDao : ItemDao {

    private val rows = MutableStateFlow<List<ItemEntity>>(emptyList())
    private val marks = mutableMapOf<String, Long>()
    private var nextKey = 1L

    /** Every row, deleted ones too. */
    val all: List<ItemEntity> get() = rows.value

    private fun visible(list: List<ItemEntity>, ownerUid: String) = list
        .filter { it.ownerUid == ownerUid && !it.isDeleted }
        .sortedWith(compareByDescending<ItemEntity> { it.createdAt }.thenByDescending { it.itemKey })

    override fun pagingSource(ownerUid: String): PagingSource<Int, ItemEntity> =
        ListPagingSource(visible(rows.value, ownerUid))

    override fun observeAll(ownerUid: String): Flow<List<ItemEntity>> = rows.map { visible(it, ownerUid) }

    override fun observe(key: Long): Flow<ItemEntity?> =
        rows.map { list -> list.firstOrNull { it.itemKey == key && !it.isDeleted } }

    override suspend fun get(key: Long): ItemEntity? = rows.value.firstOrNull { it.itemKey == key }

    override suspend fun getByRemoteId(remoteId: String): ItemEntity? = rows.value.firstOrNull { it.remoteId == remoteId }

    override suspend fun pendingSync(ownerUid: String): List<ItemEntity> =
        rows.value.filter { it.ownerUid == ownerUid && it.needsSync }.sortedBy { it.updatedAt }

    override suspend fun insert(item: ItemEntity): Long {
        require(rows.value.none { it.remoteId == item.remoteId }) { "remoteId must be unique" }
        val key = if (item.itemKey == 0L) nextKey++ else item.itemKey
        rows.value = rows.value + item.copy(itemKey = key)
        return key
    }

    override suspend fun insertAll(items: List<ItemEntity>) {
        items.forEach { insert(it) }
    }

    override suspend fun update(item: ItemEntity) {
        rows.value = rows.value.map { if (it.itemKey == item.itemKey) item else it }
    }

    override suspend fun setPictureUrl(key: Long, url: String?) {
        rows.value = rows.value.map { if (it.itemKey == key) it.copy(pictureUrl = url) else it }
    }

    override suspend fun markSynced(key: Long, updatedAt: Long): Int {
        var changed = 0
        rows.value = rows.value.map {
            if (it.itemKey == key && it.updatedAt == updatedAt) {
                changed++
                it.copy(needsSync = false, pictureNeedsUpload = false)
            } else {
                it
            }
        }
        return changed
    }

    override suspend fun delete(key: Long) {
        rows.value = rows.value.filterNot { it.itemKey == key }
    }

    override suspend fun lastPulledAt(ownerUid: String): Long? = marks[ownerUid]

    override suspend fun setSyncMark(mark: SyncMarkEntity) {
        marks[mark.ownerUid] = mark.lastPulledAt
    }
}

/** Pages over a fixed list, like Room's PagingSource: keys are positions. */
class ListPagingSource(private val items: List<ItemEntity>) : PagingSource<Int, ItemEntity>() {
    override fun getRefreshKey(state: PagingState<Int, ItemEntity>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, ItemEntity> {
        val start = params.key ?: 0
        val end = minOf(start + params.loadSize, items.size)
        return LoadResult.Page(
            data = items.subList(start, end),
            prevKey = null,
            nextKey = if (end >= items.size) null else end,
        )
    }
}
