package com.example.lostfound.data.local

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Room queries for the items table. Suspend functions and Flows run off the main thread. */
@Dao
interface ItemDao {
    /** The list screen's pages: the owner's items, newest report first. Room invalidates it after a change. */
    @Query("SELECT * FROM items WHERE ownerUid = :ownerUid AND isDeleted = 0 ORDER BY createdAt DESC, itemKey DESC")
    fun pagingSource(ownerUid: String): PagingSource<Int, ItemEntity>

    /** Every item of the owner, newest first (for the id check). */
    @Query("SELECT * FROM items WHERE ownerUid = :ownerUid AND isDeleted = 0 ORDER BY createdAt DESC, itemKey DESC")
    fun observeAll(ownerUid: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE itemKey = :key AND isDeleted = 0")
    fun observe(key: Long): Flow<ItemEntity?>

    @Query("SELECT * FROM items WHERE itemKey = :key")
    suspend fun get(key: Long): ItemEntity?

    @Query("SELECT * FROM items WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): ItemEntity?

    /** The owner's changes that Firestore does not have yet, deletes included. */
    @Query("SELECT * FROM items WHERE ownerUid = :ownerUid AND needsSync = 1 ORDER BY updatedAt")
    suspend fun pendingSync(ownerUid: String): List<ItemEntity>

    /** Returns the new item's key. */
    @Insert
    suspend fun insert(item: ItemEntity): Long

    @Insert
    suspend fun insertAll(items: List<ItemEntity>)

    @Update
    suspend fun update(item: ItemEntity)

    @Query("UPDATE items SET pictureUrl = :url WHERE itemKey = :key")
    suspend fun setPictureUrl(key: Long, url: String?)

    /**
     * Clears the sync flags, but only if the item was not changed while it was being sent (its updatedAt is
     * still the one that was sent). Returns the number of rows changed.
     */
    @Query("UPDATE items SET needsSync = 0, pictureNeedsUpload = 0 WHERE itemKey = :key AND updatedAt = :updatedAt")
    suspend fun markSynced(key: Long, updatedAt: Long): Int

    @Query("DELETE FROM items WHERE itemKey = :key")
    suspend fun delete(key: Long)

    @Query("SELECT lastPulledAt FROM sync_marks WHERE ownerUid = :ownerUid")
    suspend fun lastPulledAt(ownerUid: String): Long?

    @Upsert
    suspend fun setSyncMark(mark: SyncMarkEntity)
}
