package com.example.lostfound.data

import androidx.paging.testing.asSnapshot
import com.example.lostfound.data.local.ItemEntity
import com.example.lostfound.data.offline.InMemoryAuthRepository
import com.example.lostfound.data.offline.InMemoryPictureRemoteStore
import com.example.lostfound.testing.ControllableRemote
import com.example.lostfound.testing.FakeItemDao
import com.example.lostfound.testing.TempFilePictureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * The sync rules of SPEC.md on [OfflineFirstItemRepository]: Room first, then push and pull in the
 * background. Room is a [FakeItemDao], Firestore and Storage the in-memory stand-ins, the picture files
 * real files in a temporary folder.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineFirstItemRepositoryTest {

    private val dao = FakeItemDao()
    private val remote = ControllableRemote()
    private val pictureRemote = InMemoryPictureRemoteStore()
    private val pictures = TempFilePictureStore()
    private val auth = InMemoryAuthRepository(delayMillis = 0)
    private var now = 1_000L

    private val scarf = ItemFields(
        title = "Red scarf",
        id = "LF-2001",
        phone = "050-999-8888",
        location = "Lecture hall 3",
        date = LocalDate.of(2026, 12, 21),
        time = LocalTime.of(16, 45),
    )

    private val scopes = mutableListOf<CoroutineScope>()

    /**
     * The repository's background scope runs on the test scheduler, so advanceUntilIdle() runs its syncs.
     * (Not backgroundScope: advanceUntilIdle() does not wait for backgroundScope's work.)
     */
    private fun TestScope.repository(): OfflineFirstItemRepository {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher).also { scopes += it }
        return OfflineFirstItemRepository(
            dao = dao,
            remote = remote,
            pictureRemote = pictureRemote,
            pictures = pictures,
            currentUser = auth.currentUser,
            scope = scope,
            ioDispatcher = dispatcher,
            clock = { now },
        )
    }

    @After
    fun cancelScopes() {
        scopes.forEach { it.cancel() }
    }

    private suspend fun signUp(email: String = "test@example.com"): User {
        auth.signUp(email, "secret123")
        return auth.currentUser.value!!
    }

    private fun row(key: Long): ItemEntity = dao.all.first { it.itemKey == key }

    @Test
    fun addWritesToRoomAtOnceThenUploadsThePictureAndTheDocument() = runTest {
        val user = signUp()
        val repository = repository()
        advanceUntilIdle()
        val picture = repository.importPicture("content://picker/scarf.jpg")

        val added = repository.add(scarf.copy(picture = picture))

        // Room has it at once, waiting for the sync, and the screens see it.
        assertTrue(row(added.key).needsSync)
        assertTrue(row(added.key).pictureNeedsUpload)
        assertEquals(picture, added.pictureLocalPath)
        assertEquals(listOf(added.key), repository.items.first().map { it.key })

        advanceUntilIdle()

        val synced = row(added.key)
        assertFalse(synced.needsSync)
        assertFalse(synced.pictureNeedsUpload)
        assertNotNull(synced.pictureUrl)
        assertTrue(pictureRemote.has(user.uid, synced.remoteId))
        assertArrayEquals("content://picker/scarf.jpg".toByteArray(), pictureRemote.download(user.uid, synced.remoteId))
        val doc = remote.delegate.documentsOf(user.uid).single()
        assertEquals(synced.remoteId, doc.remoteId)
        assertEquals("Red scarf", doc.title)
        assertEquals("LF-2001", doc.id)
        assertEquals("2026-12-21", doc.date)
        assertEquals("16:45", doc.time)
        assertEquals(synced.pictureUrl, doc.pictureUrl)
        assertEquals(SyncStatus(), repository.syncStatus.value)
    }

    @Test
    fun anEditIsSentAndANewPictureReplacesTheOldOne() = runTest {
        val user = signUp()
        val repository = repository()
        val first = repository.importPicture("content://picker/first.jpg")
        val added = repository.add(scarf.copy(picture = first))
        advanceUntilIdle()
        val firstUrl = row(added.key).pictureUrl

        now = 2_000L
        val second = repository.importPicture("content://picker/second.jpg")
        val changed = scarf.copy(title = "Blue scarf", id = "LF-2002", isReturned = true, picture = second)
        assertTrue(repository.update(added.key, changed))
        assertTrue(row(added.key).needsSync)
        assertFalse(pictures.exists(first)) // the old local copy is gone

        advanceUntilIdle()

        val doc = remote.delegate.documentsOf(user.uid).single()
        assertEquals("Blue scarf", doc.title)
        assertEquals("LF-2002", doc.id)
        assertTrue(doc.isReturned)
        assertNotEquals(firstUrl, doc.pictureUrl)
        assertArrayEquals("content://picker/second.jpg".toByteArray(), pictureRemote.download(user.uid, doc.remoteId))
        assertEquals(added.key, repository.item(added.key).first()!!.key)
        assertFalse(row(added.key).needsSync)
    }

    @Test
    fun anEditThatKeepsThePictureDoesNotUploadItAgain() = runTest {
        val user = signUp()
        val repository = repository()
        val added = repository.add(scarf.copy(picture = repository.importPicture("content://picker/a.jpg")))
        advanceUntilIdle()
        val url = row(added.key).pictureUrl

        repository.update(added.key, repository.item(added.key).first()!!.toFields().copy(title = "Scarf"))
        assertFalse(row(added.key).pictureNeedsUpload)
        advanceUntilIdle()

        assertEquals(url, remote.delegate.documentsOf(user.uid).single().pictureUrl)
    }

    @Test
    fun deleteHidesTheItemAtOnceThenWritesATombstoneAndRemovesThePicture() = runTest {
        val user = signUp()
        val repository = repository()
        val picture = repository.importPicture("content://picker/scarf.jpg")
        val added = repository.add(scarf.copy(picture = picture))
        advanceUntilIdle()
        val remoteId = row(added.key).remoteId

        assertTrue(repository.delete(added.key))
        assertNull(repository.item(added.key).first())
        assertEquals(emptyList<LostItem>(), repository.items.first())
        assertFalse(pictures.exists(picture))

        advanceUntilIdle()

        assertTrue(remote.delegate.documentsOf(user.uid).single().isDeleted)
        assertFalse(pictureRemote.has(user.uid, remoteId))
        assertTrue(dao.all.isEmpty())
        assertFalse(repository.delete(added.key))
    }

    @Test
    fun returnedIsSavedLocallyAndSent() = runTest {
        val user = signUp()
        val repository = repository()
        val added = repository.add(scarf)
        advanceUntilIdle()

        repository.setReturned(added.key, true)
        assertTrue(repository.item(added.key).first()!!.isReturned)
        advanceUntilIdle()

        assertTrue(remote.delegate.documentsOf(user.uid).single().isReturned)
    }

    @Test
    fun aFailedSyncKeepsTheItemAndShowsTheErrorUntilASyncWorks() = runTest {
        signUp()
        val repository = repository()
        advanceUntilIdle()
        remote.failure = SyncError.Network

        val added = repository.add(scarf)
        advanceUntilIdle()

        assertEquals(SyncStatus(isSyncing = false, error = SyncError.Network), repository.syncStatus.value)
        assertTrue(row(added.key).needsSync)
        assertEquals(listOf(added.key), repository.items.first().map { it.key })

        remote.failure = null
        repository.refresh()
        advanceUntilIdle()

        assertEquals(SyncStatus(), repository.syncStatus.value)
        assertFalse(row(added.key).needsSync)
    }

    @Test
    fun aPermissionErrorIsReportedAsSuchAndCanBeDismissed() = runTest {
        signUp()
        val repository = repository()
        remote.failure = SyncError.PermissionDenied
        repository.add(scarf)
        advanceUntilIdle()
        assertEquals(SyncError.PermissionDenied, repository.syncStatus.value.error)

        repository.dismissSyncError()
        assertNull(repository.syncStatus.value.error)
    }

    @Test
    fun aServerThatNeverAnswersTimesOutAsANetworkError() = runTest {
        signUp()
        val repository = repository()
        remote.hang = true

        repository.add(scarf)
        advanceUntilIdle() // virtual time runs past the 30 s timeout

        assertEquals(SyncStatus(isSyncing = false, error = SyncError.Network), repository.syncStatus.value)
    }

    @Test
    fun pullBringsItemsFromAnotherPhoneWithTheirPictures() = runTest {
        val user = signUp()
        // Another phone of the same user uploaded a picture and wrote the document.
        val otherPhoneFile = pictures.save("photo from the other phone".toByteArray())
        val url = pictureRemote.upload(user.uid, "remote-1", otherPhoneFile)
        remote.delegate.upsert(
            user.uid,
            RemoteItem("remote-1", "LF-3001", "Green umbrella", "", "Gate 2", "2026-12-20", "08:30", false, url, 500, 500),
        )
        val repository = repository()

        advanceUntilIdle() // the sync that starts for the signed-in user

        val item = repository.items.first().single()
        assertEquals("Green umbrella", item.title)
        assertEquals("LF-3001", item.id)
        assertEquals(LocalDate.of(2026, 12, 20), item.date)
        assertEquals(LocalTime.of(8, 30), item.time)
        assertEquals(url, item.pictureUrl)
        val localCopy = item.pictureLocalPath!!
        assertNotEquals(otherPhoneFile, localCopy)
        assertArrayEquals("photo from the other phone".toByteArray(), pictures.bytesOf(localCopy))
    }

    @Test
    fun pullAppliesLaterChangesAndTombstonesFromAnotherPhone() = runTest {
        val user = signUp()
        remote.delegate.upsert(
            user.uid,
            RemoteItem("remote-1", "LF-3001", "Green umbrella", "", "", "2026-12-20", "08:30", false, null, 500, 500),
        )
        val repository = repository()
        advanceUntilIdle()
        val key = repository.items.first().single().key

        remote.delegate.upsert(
            user.uid,
            RemoteItem("remote-1", "LF-3001", "Green umbrella (found)", "", "", "2026-12-20", "08:30", true, null, 500, 600),
        )
        repository.refresh()
        advanceUntilIdle()
        val changed = repository.item(key).first()!!
        assertEquals("Green umbrella (found)", changed.title)
        assertTrue(changed.isReturned)

        remote.delegate.markDeleted(user.uid, "remote-1", 700)
        repository.refresh()
        advanceUntilIdle()
        assertNull(repository.item(key).first())
        assertTrue(dao.all.isEmpty())
    }

    @Test
    fun signingInStartsAPullOfThatUsersItems() = runTest {
        val uid = InMemoryAuthRepository.uidFor("test@example.com")
        remote.delegate.upsert(
            uid,
            RemoteItem("remote-1", "LF-3001", "Green umbrella", "", "", "2026-12-20", "08:30", false, null, 500, 500),
        )
        val repository = repository()
        advanceUntilIdle()
        assertEquals(emptyList<LostItem>(), repository.items.first())

        signUp("test@example.com")
        advanceUntilIdle()

        assertEquals(listOf("Green umbrella"), repository.items.first().map { it.title })
    }

    @Test
    fun eachUserSeesOnlyTheirOwnItems() = runTest {
        val repository = repository()
        signUp("first@example.com")
        repository.add(scarf)
        advanceUntilIdle()

        auth.signOut()
        assertEquals(emptyList<LostItem>(), repository.items.first())
        assertEquals(emptyList<LostItem>(), repository.pagedItems.asSnapshot())

        signUp("second@example.com")
        assertEquals(emptyList<LostItem>(), repository.items.first())
        repository.add(scarf.copy(title = "Keys", id = "LF-9"))
        advanceUntilIdle()
        assertEquals(listOf("Keys"), repository.items.first().map { it.title })

        auth.signOut()
        auth.signIn("first@example.com", "secret123")
        assertEquals(listOf("Red scarf"), repository.items.first().map { it.title })
    }

    @Test
    fun theListLoadsInPagesNewestFirst() = runTest {
        val user = signUp()
        val repository = repository()
        dao.insertAll(
            (1..100).map { n ->
                ItemEntity(
                    remoteId = "r$n", ownerUid = user.uid, visibleId = "LF-$n", title = "Item $n",
                    phone = "", location = "", reportDate = "2026-12-01", reportTime = "10:00",
                    isReturned = false, pictureLocalPath = null, pictureUrl = null,
                    createdAt = n.toLong(), updatedAt = n.toLong(), needsSync = false, pictureNeedsUpload = false,
                )
            },
        )

        // The first load is a few pages, not everything; scrolling to the end loads the rest.
        val firstLoad = repository.pagedItems.asSnapshot()
        assertTrue("first load had ${firstLoad.size} items", firstLoad.size in OfflineFirstItemRepository.PAGE_SIZE until 100)
        assertEquals("Item 100", firstLoad.first().title)

        val everything = repository.pagedItems.asSnapshot { scrollTo(index = 99) }
        assertEquals(100, everything.size)
        assertEquals("Item 1", everything.last().title)
    }

    @Test
    fun aNewItemNeedsASignedInUser() = runTest {
        val repository = repository()
        val failure = runCatching { repository.add(scarf) }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertTrue(dao.all.isEmpty())
    }
}
