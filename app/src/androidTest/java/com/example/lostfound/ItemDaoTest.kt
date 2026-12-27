package com.example.lostfound

import android.database.sqlite.SQLiteConstraintException
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lostfound.data.local.AppDatabase
import com.example.lostfound.data.local.ItemDao
import com.example.lostfound.data.local.ItemEntity
import com.example.lostfound.data.local.SyncMarkEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The Room queries on a real SQLite database (in memory). */
@RunWith(AndroidJUnit4::class)
class ItemDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: ItemDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(TestApp.context, AppDatabase::class.java).build()
        dao = db.itemDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun item(n: Int, owner: String = "alice", deleted: Boolean = false, needsSync: Boolean = false) = ItemEntity(
        remoteId = "r$n", ownerUid = owner, visibleId = "LF-$n", title = "Item $n", phone = "", location = "",
        reportDate = "2026-12-01", reportTime = "10:00", isReturned = false, pictureLocalPath = null, pictureUrl = null,
        createdAt = n.toLong(), updatedAt = n.toLong(), needsSync = needsSync, pictureNeedsUpload = false, isDeleted = deleted,
    )

    @Test
    fun anOwnerSeesOnlyTheirItemsNewestFirstAndNotTheDeletedOnes() = runBlocking {
        dao.insertAll(listOf(item(1), item(2), item(3, owner = "bob"), item(4, deleted = true)))
        assertEquals(listOf("Item 2", "Item 1"), dao.observeAll("alice").first().map { it.title })
        assertEquals(listOf("Item 3"), dao.observeAll("bob").first().map { it.title })
    }

    @Test
    fun aDeletedItemIsHiddenFromItsDetailsButStillWaitsForSync() = runBlocking {
        val key = dao.insert(item(1, deleted = true, needsSync = true))
        assertNull(dao.observe(key).first())
        assertNotNull(dao.get(key))
        assertEquals(listOf(key), dao.pendingSync("alice").map { it.itemKey })
    }

    @Test
    fun thePagingSourceLoadsOnePageAtATime() = runBlocking {
        dao.insertAll((1..50).map { item(it) })
        val result = dao.pagingSource("alice").load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false),
        )
        val page = result as PagingSource.LoadResult.Page
        assertEquals(20, page.data.size)
        assertEquals("Item 50", page.data.first().title)
        assertNotNull(page.nextKey)
    }

    @Test
    fun markSyncedOnlyClearsTheFlagsIfTheItemDidNotChangeMeanwhile() = runBlocking {
        val key = dao.insert(item(1, needsSync = true))
        assertEquals(0, dao.markSynced(key, updatedAt = 999))
        assertTrue(dao.get(key)!!.needsSync)
        assertEquals(1, dao.markSynced(key, updatedAt = 1))
        assertEquals(false, dao.get(key)!!.needsSync)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun twoItemsCannotShareARemoteId() = runBlocking<Unit> {
        dao.insert(item(1))
        dao.insert(item(1).copy(visibleId = "LF-other"))
    }

    @Test
    fun theSyncMarkIsKeptPerUser() = runBlocking {
        assertNull(dao.lastPulledAt("alice"))
        dao.setSyncMark(SyncMarkEntity("alice", 500))
        dao.setSyncMark(SyncMarkEntity("alice", 700))
        assertEquals(700L, dao.lastPulledAt("alice"))
        assertNull(dao.lastPulledAt("bob"))
    }
}
